package edu.cjlu.loong.ui.swing;

import edu.cjlu.loong.model.MenuItem;
import edu.cjlu.loong.service.RestaurantService;

import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import java.awt.*;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

/**
 * Menu administration screen: lists every dish and lets the staff add a dish, change a price or
 * mark a dish as sold out.
 *
 * <p>All database work runs on a worker thread: a Derby query on the event dispatch thread would
 * freeze the window while the disk is busy. Results are applied back on the event thread.
 */
public final class MenuPanel extends JPanel {

    private final RestaurantService service;
    private final MenuTableModel model = new MenuTableModel();
    private final JTable table = new JTable(model);
    private final JLabel status = new JLabel("Loading...");
    private final JButton changePriceButton = new JButton("Change price...");
    private final JButton availabilityButton = new JButton("Mark sold out");

    public MenuPanel(RestaurantService service) {
        super(new BorderLayout(0, 10));
        this.service = Objects.requireNonNull(service, "service");
        setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));

        table.setRowHeight(26);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        table.setPreferredScrollableViewportSize(new Dimension(840, 360));
        table.getTableHeader().setReorderingAllowed(false);
        table.getSelectionModel().addListSelectionListener(event -> updateButtons());
        setColumnWidths();

        add(header(), BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(status, BorderLayout.SOUTH);

        reload();
    }

    private JPanel header() {
        JPanel bar = new JPanel(new BorderLayout());
        JLabel title = new JLabel("Menu");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
        bar.add(title, BorderLayout.WEST);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        JButton addButton = new JButton("New dish...");
        addButton.addActionListener(event -> addDish());
        changePriceButton.addActionListener(event -> changePrice());
        availabilityButton.addActionListener(event -> toggleAvailability());
        JButton refreshButton = new JButton("Refresh");
        refreshButton.addActionListener(event -> reload());
        buttons.add(addButton);
        buttons.add(changePriceButton);
        buttons.add(availabilityButton);
        buttons.add(refreshButton);
        bar.add(buttons, BorderLayout.EAST);
        return bar;
    }

    private void reload() {
        status.setText("Loading...");
        background(service::menu, this::showMenu);
    }

    private void showMenu(List<MenuItem> menu) {
        Long selectedId = selectedDish() == null ? null : (long) selectedDish().id();
        model.setDishes(menu);
        if (selectedId != null) {
            selectDish(selectedId.intValue());
        }
        long available = menu.stream().filter(MenuItem::available).count();
        status.setText(menu.size() + " dishes, " + available + " available");
        updateButtons();
    }

    private void addDish() {
        JTextField name = new JTextField(18);
        JTextField category = new JTextField(12);
        JTextField price = new JTextField(8);

        JPanel form = new JPanel(new GridLayout(0, 2, 8, 8));
        form.add(new JLabel("Name"));
        form.add(name);
        form.add(new JLabel("Category"));
        form.add(category);
        form.add(new JLabel("Price (CNY)"));
        form.add(price);

        int choice = JOptionPane.showConfirmDialog(this, form, "New dish",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) {
            return;
        }

        BigDecimal value;
        try {
            value = new BigDecimal(price.getText().trim());
        } catch (NumberFormatException e) {
            showError(new IllegalArgumentException("Price must be a number such as 24.00."));
            return;
        }

        String dishName = name.getText();
        String dishCategory = category.getText();
        background(() -> {
            service.addDish(dishName, dishCategory, value);
            return service.menu();
        }, this::showMenu);
    }

    private void changePrice() {
        MenuItem selected = selectedDish();
        if (selected == null) {
            return;
        }
        String input = JOptionPane.showInputDialog(this,
                "New price for " + selected.name() + " (CNY)", selected.price().toPlainString());
        if (input == null) {
            return;
        }
        BigDecimal value;
        try {
            value = new BigDecimal(input.trim());
        } catch (NumberFormatException e) {
            showError(new IllegalArgumentException("Price must be a number such as 24.00."));
            return;
        }
        int id = selected.id();
        background(() -> {
            service.changePrice(id, value);
            return service.menu();
        }, this::showMenu);
    }

    private void toggleAvailability() {
        MenuItem selected = selectedDish();
        if (selected == null) {
            return;
        }
        int id = selected.id();
        boolean available = !selected.available();
        background(() -> {
            service.setAvailability(id, available);
            return service.menu();
        }, this::showMenu);
    }

    private MenuItem selectedDish() {
        int row = table.getSelectedRow();
        return row < 0 ? null : model.dishAt(row);
    }

    private void selectDish(int id) {
        for (int row = 0; row < model.getRowCount(); row++) {
            if (model.dishAt(row).id() == id) {
                table.setRowSelectionInterval(row, row);
                return;
            }
        }
    }

    private void updateButtons() {
        MenuItem selected = selectedDish();
        boolean hasSelection = selected != null;
        changePriceButton.setEnabled(hasSelection);
        availabilityButton.setEnabled(hasSelection);
        availabilityButton.setText(hasSelection && !selected.available() ? "Mark available" : "Mark sold out");
    }

    /** Fixed widths keep the availability column visible instead of pushing it out of the viewport. */
    private void setColumnWidths() {
        int[] widths = {60, 240, 140, 120, 110};
        for (int column = 0; column < widths.length && column < table.getColumnModel().getColumnCount(); column++) {
            table.getColumnModel().getColumn(column).setPreferredWidth(widths[column]);
        }
    }

    /** Runs storage work off the event thread and applies the result back on it. */
    private <T> void background(Callable<T> work, Consumer<T> onSuccess) {
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return work.call();
            }

            @Override
            protected void done() {
                try {
                    onSuccess.accept(get());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    showError(e.getCause());
                }
            }
        }.execute();
    }

    private void showError(Throwable failure) {
        Throwable cause = failure instanceof ExecutionException && failure.getCause() != null
                ? failure.getCause() : failure;
        String message = cause instanceof UncheckedIOException && cause.getCause() != null
                ? cause.getCause().getMessage() : cause.getMessage();
        status.setText("Action failed");
        JOptionPane.showMessageDialog(this, message, "Cannot complete the action",
                JOptionPane.ERROR_MESSAGE);
    }

    /** Read-only table model; formatting lives here so the view never touches domain types. */
    private static final class MenuTableModel extends AbstractTableModel {

        private static final String[] COLUMNS = {"ID", "Dish", "Category", "Price (CNY)", "Available"};
        private List<MenuItem> dishes = List.of();

        void setDishes(List<MenuItem> dishes) {
            this.dishes = List.copyOf(dishes);
            fireTableDataChanged();
        }

        MenuItem dishAt(int row) {
            return dishes.get(row);
        }

        @Override
        public int getRowCount() {
            return dishes.size();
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
        public Class<?> getColumnClass(int column) {
            return switch (column) {
                case 0 -> Integer.class;
                case 4 -> Boolean.class;
                default -> String.class;
            };
        }

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }

        @Override
        public Object getValueAt(int row, int column) {
            MenuItem dish = dishes.get(row);
            return switch (column) {
                case 0 -> dish.id();
                case 1 -> dish.name();
                case 2 -> dish.category();
                case 3 -> String.format(Locale.ROOT, "%.2f", dish.price());
                default -> dish.available();
            };
        }
    }
}
