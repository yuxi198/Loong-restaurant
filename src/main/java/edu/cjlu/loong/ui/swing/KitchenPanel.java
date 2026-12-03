package edu.cjlu.loong.ui.swing;

import edu.cjlu.loong.model.Order;
import edu.cjlu.loong.model.OrderItem;
import edu.cjlu.loong.service.OrderListener;
import edu.cjlu.loong.service.RestaurantService;

import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import java.awt.*;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Kitchen board: the orders that are waiting to be cooked, oldest first.
 *
 * <p>It refreshes from the {@link OrderListener} event rather than from a timer, so an order
 * submitted in the waiter workspace appears here as soon as it is stored. The screen only offers
 * the move that the current status allows; the service still enforces the rule.
 */
public final class KitchenPanel extends JPanel implements OrderListener {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final RestaurantService service;
    private final QueueModel model = new QueueModel();
    private final JTable table = new JTable(model);

    private final JButton startButton = new JButton("Start preparing");
    private final JButton readyButton = new JButton("Mark ready");
    private final JButton refreshButton = new JButton("Refresh");
    private final JLabel hintLabel = new JLabel(" ");

    private List<Order> queue = List.of();

    public KitchenPanel(RestaurantService service) {
        super(new BorderLayout(0, 10));
        this.service = service;
        setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));

        add(header(), BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(actions(), BorderLayout.SOUTH);

        wireActions();
        service.orderEvents().addListener(this);
        reload();
    }

    /** Called by the service after any stored order change; hops back to the event thread. */
    @Override
    public void orderChanged(int orderId) {
        SwingUtilities.invokeLater(this::reload);
    }

    // ------------------------------------------------------------------ layout

    private JComponent header() {
        JLabel title = new JLabel("Kitchen queue");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 16f));

        JPanel header = new JPanel(new BorderLayout());
        header.add(title, BorderLayout.WEST);
        header.add(new JLabel("Updates automatically when an order is submitted or finished."),
                BorderLayout.EAST);
        header.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));
        return header;
    }

    private JComponent actions() {
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        buttons.add(startButton);
        buttons.add(readyButton);
        buttons.add(refreshButton);

        JPanel pane = new JPanel(new BorderLayout(0, 6));
        pane.add(buttons, BorderLayout.NORTH);
        pane.add(hintLabel, BorderLayout.SOUTH);
        pane.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
        return pane;
    }

    private void wireActions() {
        table.setRowHeight(26);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setReorderingAllowed(false);

        table.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                render();
            }
        });
        startButton.addActionListener(event -> advance(true));
        readyButton.addActionListener(event -> advance(false));
        refreshButton.addActionListener(event -> reload());
    }

    // ------------------------------------------------------------------ data

    private void reload() {
        SwingTasks.run(this, service::kitchenQueue, orders -> {
            queue = orders;
            model.setRows(orders);
            render();
        });
    }

    private void advance(boolean start) {
        Order selected = selectedOrder();
        if (selected == null) {
            return;
        }
        int orderId = selected.id();
        if (start) {
            SwingTasks.run(this, () -> {
                service.startPreparing(orderId);
                return orderId;
            }, id -> hintLabel.setText("Order " + id + " is being prepared."));
        } else {
            SwingTasks.run(this, () -> {
                service.markReady(orderId);
                return orderId;
            }, id -> hintLabel.setText("Order " + id + " is ready to serve."));
        }
    }

    private void render() {
        Order selected = selectedOrder();
        KitchenActions actions = selected == null
                ? KitchenActions.NONE
                : KitchenActions.forStatus(selected.status());
        startButton.setEnabled(actions.canStartPreparing());
        readyButton.setEnabled(actions.canMarkReady());
        hintLabel.setText(queue.isEmpty()
                ? "No orders waiting."
                : queue.size() + " order(s) in the kitchen.");
    }

    private Order selectedOrder() {
        int row = table.getSelectedRow();
        return row < 0 ? null : model.orderAt(row);
    }

    // ------------------------------------------------------------------ table

    private static final class QueueModel extends AbstractTableModel {

        private static final String[] COLUMNS =
                {"Order", "Table", "Status", "Submitted", "Waiting", "Dishes"};

        private List<Order> rows = List.of();

        void setRows(List<Order> rows) {
            this.rows = List.copyOf(rows);
            fireTableDataChanged();
        }

        Order orderAt(int row) {
            return rows.get(row);
        }

        @Override public int getRowCount() { return rows.size(); }

        @Override public int getColumnCount() { return COLUMNS.length; }

        @Override public String getColumnName(int column) { return COLUMNS[column]; }

        @Override
        public Object getValueAt(int row, int column) {
            Order order = rows.get(row);
            return switch (column) {
                case 0 -> order.id();
                case 1 -> order.tableNumber();
                case 2 -> order.status();
                case 3 -> order.submittedAt() == null ? "" : TIME.format(order.submittedAt());
                case 4 -> waitingFor(order.submittedAt());
                case 5 -> dishes(order.items());
                default -> "";
            };
        }

        private static String waitingFor(LocalDateTime submittedAt) {
            if (submittedAt == null) {
                return "";
            }
            long minutes = Duration.between(submittedAt, LocalDateTime.now()).toMinutes();
            return minutes < 1 ? "<1 min" : minutes + " min";
        }

        private static String dishes(List<OrderItem> items) {
            return items.stream()
                    .map(item -> item.dishName() + " x" + item.quantity())
                    .collect(Collectors.joining(", "));
        }
    }
}
