package edu.cjlu.loong.ui.swing;

import edu.cjlu.loong.model.Order;
import edu.cjlu.loong.model.OrderStatus;
import edu.cjlu.loong.service.OrderListener;
import edu.cjlu.loong.service.RestaurantService;

import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;

/**
 * Read-only history of settled orders: everything that reached {@link OrderStatus#PAID}, newest
 * first.
 *
 * <p>It subscribes to the same change event as the kitchen board, so a checkout made in the waiter
 * workspace shows up here immediately. The screen changes nothing, which is why it only holds the
 * service's read side.
 */
public final class HistoryPanel extends JPanel implements OrderListener {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final RestaurantService service;
    private final HistoryModel model = new HistoryModel();
    private final JTable table = new JTable(model);
    private final JLabel summaryLabel = new JLabel(" ");

    public HistoryPanel(RestaurantService service) {
        super(new BorderLayout(0, 10));
        this.service = service;
        setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));

        add(header(), BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(footer(), BorderLayout.SOUTH);

        table.setRowHeight(26);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setReorderingAllowed(false);

        service.orderEvents().addListener(this);
        reload();
    }

    @Override
    public void orderChanged(int orderId) {
        SwingUtilities.invokeLater(this::reload);
    }

    // ------------------------------------------------------------------ layout

    private JComponent header() {
        JLabel title = new JLabel("Paid orders");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 16f));

        JPanel header = new JPanel(new BorderLayout());
        header.add(title, BorderLayout.WEST);
        header.add(new JLabel("Settled bills, newest first."), BorderLayout.EAST);
        header.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));
        return header;
    }

    private JComponent footer() {
        JButton refreshButton = new JButton("Refresh");
        refreshButton.addActionListener(event -> reload());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        buttons.add(refreshButton);

        JPanel pane = new JPanel(new BorderLayout(0, 6));
        pane.add(buttons, BorderLayout.NORTH);
        pane.add(summaryLabel, BorderLayout.SOUTH);
        pane.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
        return pane;
    }

    // ------------------------------------------------------------------ data

    private void reload() {
        SwingTasks.run(this, service::orders, all -> {
            List<Order> paid = all.stream()
                    .filter(order -> order.status() == OrderStatus.PAID)
                    .sorted(Comparator.comparingInt(Order::id).reversed())
                    .toList();
            model.setRows(paid);
            BigDecimal takings = paid.stream()
                    .map(Order::total)
                    .reduce(new BigDecimal("0.00"), BigDecimal::add);
            summaryLabel.setText(paid.isEmpty()
                    ? "No paid orders yet."
                    : paid.size() + " paid order(s), total CNY " + takings.toPlainString());
        });
    }

    // ------------------------------------------------------------------ table

    private static final class HistoryModel extends AbstractTableModel {

        private static final String[] COLUMNS = {"Order", "Table", "Submitted", "Lines", "Total (CNY)"};

        private List<Order> rows = List.of();

        void setRows(List<Order> rows) {
            this.rows = List.copyOf(rows);
            fireTableDataChanged();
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
                case 2 -> order.submittedAt() == null ? "" : WHEN.format(order.submittedAt());
                case 3 -> order.items().size();
                case 4 -> order.total().toPlainString();
                default -> "";
            };
        }
    }
}
