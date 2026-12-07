package edu.cjlu.loong.ui.swing;

import edu.cjlu.loong.model.MenuItem;
import edu.cjlu.loong.model.Order;
import edu.cjlu.loong.model.OrderItem;
import edu.cjlu.loong.model.OrderStatus;
import edu.cjlu.loong.service.OrderListener;
import edu.cjlu.loong.service.RestaurantService;

import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

/**
 * Waiter workspace: pick a table, build the order, send it to the kitchen, serve it and take payment.
 *
 * <p>The screen never decides a business rule. It only offers the actions that
 * {@link OrderActions} allows for the current status, and shows whatever message the service
 * raises, so an illegal move is impossible to trigger and easy to understand when it happens.
 */
public final class OrderPanel extends JPanel implements OrderListener {

    private final RestaurantService service;

    private final TablesModel tablesModel = new TablesModel();
    private final JTable tablesTable = new JTable(tablesModel);
    private final ItemsModel itemsModel = new ItemsModel();
    private final JTable itemsTable = new JTable(itemsModel);

    private final JLabel orderLabel = new JLabel("No table selected");
    private final JLabel statusLabel = new JLabel(" ");
    private final JLabel totalLabel = new JLabel(" ");
    private final JLabel hintLabel = new JLabel("Select a free table to start an order.");

    private final JComboBox<MenuItem> dishBox = new JComboBox<>();
    private final JSpinner quantityBox = new JSpinner(new SpinnerNumberModel(1, 1, 99, 1));
    private final JTextField noteField = new JTextField(14);

    private final JButton startButton = new JButton("Start order");
    private final JButton addButton = new JButton("Add dish");
    private final JButton editButton = new JButton("Change quantity");
    private final JButton removeButton = new JButton("Remove line");
    private final JButton submitButton = new JButton("Submit to kitchen");
    private final JButton serveButton = new JButton("Mark served");
    private final JButton checkoutButton = new JButton("Checkout");

    private List<Order> orders = List.of();
    private Order current;
    private int currentOrderId;
    /** Set while the table selection is changed by code, so the listener does not override it. */
    private boolean syncing;

    public OrderPanel(RestaurantService service) {
        super(new BorderLayout(12, 0));
        this.service = service;
        setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));

        add(tablesPane(), BorderLayout.WEST);
        add(detailPane(), BorderLayout.CENTER);
        wireActions();
        service.orderEvents().addListener(this);
        reload();
    }

    /**
     * Called when an order changes, including one advanced from the kitchen. Without this the waiter
     * screen kept the status it loaded last, so an order the kitchen had marked ready still looked
     * pending and its serve button stayed disabled.
     */
    @Override
    public void orderChanged(int orderId) {
        SwingUtilities.invokeLater(this::reload);
    }

    // ------------------------------------------------------------------ layout

    private JComponent tablesPane() {
        tablesTable.setRowHeight(26);
        tablesTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tablesTable.getTableHeader().setReorderingAllowed(false);
        tablesTable.getColumnModel().getColumn(0).setPreferredWidth(70);
        tablesTable.getColumnModel().getColumn(1).setPreferredWidth(150);

        JPanel pane = new JPanel(new BorderLayout(0, 8));
        JLabel title = new JLabel("Tables");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 16f));
        pane.add(title, BorderLayout.NORTH);
        pane.add(new JScrollPane(tablesTable), BorderLayout.CENTER);
        pane.setPreferredSize(new Dimension(230, 0));
        return pane;
    }

    private JComponent detailPane() {
        itemsTable.setRowHeight(26);
        itemsTable.setFillsViewportHeight(true);
        itemsTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        itemsTable.getTableHeader().setReorderingAllowed(false);

        JPanel header = new JPanel(new BorderLayout());
        JPanel identity = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 0));
        orderLabel.setFont(orderLabel.getFont().deriveFont(Font.BOLD, 16f));
        identity.add(orderLabel);
        identity.add(statusLabel);
        header.add(identity, BorderLayout.WEST);
        header.add(totalLabel, BorderLayout.EAST);
        header.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));

        JPanel pane = new JPanel(new BorderLayout(0, 8));
        pane.add(header, BorderLayout.NORTH);
        pane.add(new JScrollPane(itemsTable), BorderLayout.CENTER);
        pane.add(actionPane(), BorderLayout.SOUTH);
        return pane;
    }

    private JComponent actionPane() {
        JPanel addRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        addRow.add(new JLabel("Dish"));
        dishBox.setPreferredSize(new Dimension(220, 26));
        dishBox.setRenderer(new DishRenderer());
        addRow.add(dishBox);
        addRow.add(new JLabel("Qty"));
        addRow.add(quantityBox);
        addRow.add(new JLabel("Note"));
        addRow.add(noteField);
        addRow.add(addButton);

        JPanel buttonRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        buttonRow.add(startButton);
        buttonRow.add(editButton);
        buttonRow.add(removeButton);
        buttonRow.add(submitButton);
        buttonRow.add(serveButton);
        buttonRow.add(checkoutButton);

        JPanel bottom = new JPanel(new BorderLayout(0, 6));
        bottom.add(addRow, BorderLayout.NORTH);
        bottom.add(buttonRow, BorderLayout.CENTER);
        bottom.add(hintLabel, BorderLayout.SOUTH);
        bottom.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
        return bottom;
    }

    private void wireActions() {
        tablesTable.getSelectionModel().addListSelectionListener(event -> {
            if (event.getValueIsAdjusting() || syncing) {
                return;
            }
            selectTable();
        });
        startButton.addActionListener(event -> startOrder());
        addButton.addActionListener(event -> addDish());
        editButton.addActionListener(event -> changeQuantity());
        removeButton.addActionListener(event -> removeLine());
        submitButton.addActionListener(event -> submitOrder());
        serveButton.addActionListener(event -> markServed());
        checkoutButton.addActionListener(event -> checkout());
    }

    // ------------------------------------------------------------------ data

    private void reload() {
        Integer table = selectedTable();
        SwingTasks.run(this, () -> new Screen(service.menu(), service.orders()),
                screen -> apply(screen, table));
    }

    private void apply(Screen screen, Integer preferredTable) {
        orders = screen.orders();
        tablesModel.setOrders(orders);
        updateDishChoices(screen.menu());

        Order resolved = currentOrderId == 0 ? null : byId(currentOrderId);
        if (resolved == null && preferredTable != null) {
            resolved = activeOrderAt(preferredTable);
        }
        current = resolved;
        currentOrderId = resolved == null ? 0 : resolved.id();
        if (current != null) {
            selectTableRow(current.tableNumber());
        }
        render();
    }

    private void selectTable() {
        int row = tablesTable.getSelectedRow();
        if (row < 0) {
            current = null;
            currentOrderId = 0;
            render();
            return;
        }
        current = activeOrderAt(tablesModel.tableAt(row));
        currentOrderId = current == null ? 0 : current.id();
        render();
    }

    private Order byId(int id) {
        return orders.stream().filter(order -> order.id() == id).findFirst().orElse(null);
    }

    private Order activeOrderAt(int table) {
        return orders.stream()
                .filter(Order::active)
                .filter(order -> order.tableNumber() == table)
                .findFirst()
                .orElse(null);
    }

    private Integer selectedTable() {
        int row = tablesTable.getSelectedRow();
        return row < 0 ? null : tablesModel.tableAt(row);
    }

    private void selectTableRow(int table) {
        int row = table - 1;
        if (row >= 0 && row < tablesModel.getRowCount() && tablesTable.getSelectedRow() != row) {
            syncing = true;
            try {
                tablesTable.setRowSelectionInterval(row, row);
            } finally {
                syncing = false;
            }
        }
    }

    private void updateDishChoices(List<MenuItem> menu) {
        Object selected = dishBox.getSelectedItem();
        int previousId = selected instanceof MenuItem dish ? dish.id() : 0;
        DefaultComboBoxModel<MenuItem> model = new DefaultComboBoxModel<>();
        for (MenuItem dish : menu) {
            if (dish.available()) {
                model.addElement(dish);
            }
        }
        dishBox.setModel(model);
        for (int index = 0; index < model.getSize(); index++) {
            if (model.getElementAt(index).id() == previousId) {
                dishBox.setSelectedIndex(index);
                return;
            }
        }
    }

    // ------------------------------------------------------------------ actions

    private void startOrder() {
        Integer table = selectedTable();
        if (table == null) {
            hintLabel.setText("Select a table first.");
            return;
        }
        SwingTasks.run(this, () -> service.createOrder(table), created -> {
            currentOrderId = created.id();
            hintLabel.setText("Order " + created.id() + " started for table " + created.tableNumber() + ".");
            reload();
        });
    }

    private void addDish() {
        if (current == null) {
            return;
        }
        MenuItem dish = (MenuItem) dishBox.getSelectedItem();
        if (dish == null) {
            hintLabel.setText("No available dish to add.");
            return;
        }
        int quantity = (Integer) quantityBox.getValue();
        String note = noteField.getText();
        int orderId = current.id();
        SwingTasks.run(this, () -> {
            service.addItem(orderId, dish.id(), quantity, note);
            return service.order(orderId);
        }, updated -> {
            current = updated;
            currentOrderId = updated.id();
            noteField.setText("");
            hintLabel.setText(dish.name() + " added.");
            reload();
        });
    }

    private void changeQuantity() {
        if (current == null) {
            return;
        }
        int row = itemsTable.getSelectedRow();
        if (row < 0) {
            hintLabel.setText("Select an order line first.");
            return;
        }
        OrderItem line = itemsModel.itemAt(row);
        String input = JOptionPane.showInputDialog(this,
                "Quantity for " + line.dishName() + " (1-99)", line.quantity());
        if (input == null) {
            return;
        }
        int quantity;
        try {
            quantity = Integer.parseInt(input.trim());
        } catch (NumberFormatException e) {
            hintLabel.setText("Quantity must be a whole number between 1 and 99.");
            return;
        }
        int orderId = current.id();
        int lineNumber = row + 1;
        SwingTasks.run(this, () -> {
            service.editItem(orderId, lineNumber, quantity, line.note());
            return service.order(orderId);
        }, updated -> {
            current = updated;
            hintLabel.setText("Line " + lineNumber + " updated.");
            reload();
        });
    }

    private void removeLine() {
        if (current == null) {
            return;
        }
        int row = itemsTable.getSelectedRow();
        if (row < 0) {
            hintLabel.setText("Select an order line first.");
            return;
        }
        OrderItem line = itemsModel.itemAt(row);
        int answer = JOptionPane.showConfirmDialog(this,
                "Remove " + line.dishName() + " x" + line.quantity() + " from the order?",
                "Remove line", JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (answer != JOptionPane.OK_OPTION) {
            return;
        }
        int orderId = current.id();
        int lineNumber = row + 1;
        SwingTasks.run(this, () -> {
            service.removeItem(orderId, lineNumber);
            return service.order(orderId);
        }, updated -> {
            current = updated;
            hintLabel.setText("Line removed.");
            reload();
        });
    }

    private void submitOrder() {
        if (current == null) {
            return;
        }
        int orderId = current.id();
        SwingTasks.run(this, () -> {
            service.submit(orderId);
            return service.order(orderId);
        }, updated -> {
            current = updated;
            hintLabel.setText("Order " + orderId + " sent to the kitchen.");
            reload();
        });
    }

    private void markServed() {
        if (current == null) {
            return;
        }
        int orderId = current.id();
        SwingTasks.run(this, () -> {
            service.confirmServing(orderId);
            return service.order(orderId);
        }, updated -> {
            current = updated;
            hintLabel.setText("Order " + orderId + " served.");
            reload();
        });
    }

    private void checkout() {
        if (current == null) {
            return;
        }
        String total = String.format(Locale.ROOT, "%.2f", current.total());
        int answer = JOptionPane.showConfirmDialog(this,
                "Confirm payment of CNY " + total + " for order " + current.id() + "?",
                "Checkout", JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (answer != JOptionPane.OK_OPTION) {
            return;
        }
        int orderId = current.id();
        SwingTasks.run(this, () -> {
            service.checkout(orderId, true);
            return service.order(orderId);
        }, updated -> {
            current = updated;
            hintLabel.setText("Order " + orderId + " paid. The table is free again.");
            reload();
        });
    }

    // ------------------------------------------------------------------ rendering

    private void render() {
        boolean hasOrder = current != null;
        orderLabel.setText(hasOrder
                ? "Order #" + current.id() + "   Table " + current.tableNumber()
                : (selectedTable() == null ? "No table selected" : "Table " + selectedTable() + " is free"));
        statusLabel.setText(hasOrder ? current.status().name() : " ");
        totalLabel.setText(hasOrder
                ? "Total  CNY " + String.format(Locale.ROOT, "%.2f", current.total()) : " ");
        itemsModel.setItems(hasOrder ? current.items() : List.of());

        OrderActions actions = hasOrder
                ? OrderActions.forStatus(current.status())
                : new OrderActions(false, false, false, false);

        startButton.setEnabled(!hasOrder && selectedTable() != null);
        addButton.setEnabled(hasOrder && actions.canEditLines());
        editButton.setEnabled(hasOrder && actions.canEditLines() && itemsTable.getSelectedRow() >= 0);
        removeButton.setEnabled(hasOrder && actions.canEditLines() && itemsTable.getSelectedRow() >= 0);
        submitButton.setEnabled(hasOrder && actions.canSubmit() && !current.items().isEmpty());
        serveButton.setEnabled(hasOrder && actions.canServe());
        checkoutButton.setEnabled(hasOrder && actions.canCheckout());
        dishBox.setEnabled(hasOrder && actions.canEditLines());
        quantityBox.setEnabled(hasOrder && actions.canEditLines());
        noteField.setEnabled(hasOrder && actions.canEditLines());
    }

    /** The two reads a screen needs, fetched together so the tables and the menu stay in step. */
    private record Screen(List<MenuItem> menu, List<Order> orders) {
    }

    private static final class TablesModel extends AbstractTableModel {

        private static final String[] COLUMNS = {"Table", "State"};
        private Order[] active = new Order[Order.MAX_TABLE + 1];

        void setOrders(List<Order> orders) {
            active = new Order[Order.MAX_TABLE + 1];
            for (Order order : orders) {
                if (order.active() && order.tableNumber() >= 1 && order.tableNumber() <= Order.MAX_TABLE) {
                    active[order.tableNumber()] = order;
                }
            }
            fireTableDataChanged();
        }

        int tableAt(int row) {
            return row + 1;
        }

        @Override
        public int getRowCount() {
            return Order.MAX_TABLE;
        }

        @Override
        public int getColumnCount() {
            return COLUMNS.length;
        }

        @Override
        public String getColumnName(int column) {
            return COLUMNS[column];
        }

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }

        @Override
        public Object getValueAt(int row, int column) {
            int table = row + 1;
            if (column == 0) {
                return table;
            }
            Order order = active[table];
            return order == null ? "Free" : order.status() + "  #" + order.id();
        }
    }

    private static final class ItemsModel extends AbstractTableModel {

        private static final String[] COLUMNS = {"Line", "Dish", "Qty", "Unit price", "Subtotal", "Note"};
        private List<OrderItem> items = List.of();

        void setItems(List<OrderItem> items) {
            this.items = List.copyOf(items);
            fireTableDataChanged();
        }

        OrderItem itemAt(int row) {
            return items.get(row);
        }

        @Override
        public int getRowCount() {
            return items.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMNS.length;
        }

        @Override
        public String getColumnName(int column) {
            return COLUMNS[column];
        }

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }

        @Override
        public Object getValueAt(int row, int column) {
            OrderItem item = items.get(row);
            BigDecimal subtotal = item.subtotal();
            return switch (column) {
                case 0 -> row + 1;
                case 1 -> item.dishName();
                case 2 -> item.quantity();
                case 3 -> String.format(Locale.ROOT, "%.2f", item.unitPrice());
                case 4 -> String.format(Locale.ROOT, "%.2f", subtotal);
                default -> item.note();
            };
        }
    }

    private static final class DishRenderer extends DefaultListCellRenderer {

        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                      boolean selected, boolean focused) {
            super.getListCellRendererComponent(list, value, index, selected, focused);
            if (value instanceof MenuItem dish) {
                setText(dish.name() + "  -  " + String.format(Locale.ROOT, "%.2f", dish.price()));
            }
            return this;
        }
    }
}
