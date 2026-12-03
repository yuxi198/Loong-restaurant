package edu.cjlu.loong.ui.swing;

import edu.cjlu.loong.model.Order;
import edu.cjlu.loong.service.OrderListener;
import edu.cjlu.loong.service.RestaurantService;

import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * Read-only history of settled orders, newest first, with an optional table and date filter.
 *
 * <p>The screen never filters in memory and never decides a rule: it passes the filter to the
 * reporting port, which turns it into SQL, and shows what comes back. It also subscribes to the
 * order event so a checkout made elsewhere appears without pressing Refresh.
 */
public final class HistoryPanel extends JPanel implements OrderListener {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final String DATE_HINT = "Use yyyy-MM-dd, for example 2026-12-03.";

    private final RestaurantService service;
    private final HistoryModel model = new HistoryModel();
    private final JTable table = new JTable(model);

    private final JTextField tableField = new JTextField(4);
    private final JTextField fromField = new JTextField(9);
    private final JTextField toField = new JTextField(9);
    private final JLabel summaryLabel = new JLabel(" ");

    /** The filter of the last successful Apply, reused by the refresh triggered by an order event. */
    private Filter filter = Filter.none();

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

        JLabel hint = new JLabel("Blank fields mean no restriction.");
        JPanel header = new JPanel(new BorderLayout());
        header.add(title, BorderLayout.WEST);
        header.add(hint, BorderLayout.EAST);
        header.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));
        return header;
    }

    private JComponent footer() {
        JButton applyButton = new JButton("Apply filter");
        JButton clearButton = new JButton("Clear");
        JButton refreshButton = new JButton("Refresh");

        applyButton.addActionListener(event -> applyFilter());
        clearButton.addActionListener(event -> clearFilter());
        refreshButton.addActionListener(event -> reload());
        fromField.setToolTipText(DATE_HINT);
        toField.setToolTipText(DATE_HINT);

        JPanel fields = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        fields.add(new JLabel("Table"));
        fields.add(tableField);
        fields.add(new JLabel("From"));
        fields.add(fromField);
        fields.add(new JLabel("To"));
        fields.add(toField);
        fields.add(applyButton);
        fields.add(clearButton);
        fields.add(refreshButton);

        JPanel pane = new JPanel(new BorderLayout(0, 6));
        pane.add(fields, BorderLayout.NORTH);
        pane.add(summaryLabel, BorderLayout.SOUTH);
        pane.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
        return pane;
    }

    // ------------------------------------------------------------------ filter

    private void applyFilter() {
        try {
            filter = readFilter();
        } catch (IllegalArgumentException rejected) {
            summaryLabel.setText(rejected.getMessage());
            return;
        }
        reload();
    }

    private void clearFilter() {
        tableField.setText("");
        fromField.setText("");
        toField.setText("");
        filter = Filter.none();
        reload();
    }

    /** Parsed on the event thread, before any database work, so a typo never reaches a query. */
    private Filter readFilter() {
        Integer tableNumber = null;
        String tableText = tableField.getText().trim();
        if (!tableText.isEmpty()) {
            try {
                tableNumber = Integer.valueOf(tableText);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Table must be a whole number between 1 and 20, or blank.");
            }
            if (tableNumber < Order.MIN_TABLE || tableNumber > Order.MAX_TABLE) {
                throw new IllegalArgumentException("Table must be between " + Order.MIN_TABLE
                        + " and " + Order.MAX_TABLE + ", or blank.");
            }
        }
        LocalDateTime from = parseDay(fromField.getText(), false);
        LocalDateTime to = parseDay(toField.getText(), true);
        if (from != null && to != null && !to.isAfter(from)) {
            throw new IllegalArgumentException("The To date must not be earlier than the From date.");
        }
        return new Filter(tableNumber, from, to);
    }

    /** A blank field means no bound; the upper bound is exclusive, so a whole day is included. */
    private static LocalDateTime parseDay(String text, boolean endOfRange) {
        String value = text == null ? "" : text.trim();
        if (value.isEmpty()) {
            return null;
        }
        try {
            LocalDate day = LocalDate.parse(value);
            return endOfRange ? day.plusDays(1).atStartOfDay() : day.atStartOfDay();
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(DATE_HINT);
        }
    }

    // ------------------------------------------------------------------ data

    private void reload() {
        Filter active = filter;
        SwingTasks.run(this,
                () -> service.history().paidOrders(active.tableNumber(), active.from(), active.to()),
                paid -> {
                    model.setRows(paid);
                    BigDecimal takings = paid.stream()
                            .map(Order::total)
                            .reduce(new BigDecimal("0.00"), BigDecimal::add);
                    summaryLabel.setText(paid.isEmpty()
                            ? "No paid order matches the filter."
                            : paid.size() + " paid order(s), total CNY " + takings.toPlainString());
                });
    }

    private record Filter(Integer tableNumber, LocalDateTime from, LocalDateTime to) {
        static Filter none() {
            return new Filter(null, null, null);
        }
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
