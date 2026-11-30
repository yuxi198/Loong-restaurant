package edu.cjlu.loong.ui;
import edu.cjlu.loong.model.*;
import edu.cjlu.loong.service.*;
import java.io.*;
import java.math.BigDecimal;
import java.util.*;
/** Interaction for the waiter workspace only. */
public final class WaiterWorkspace implements Workspace {
    private final ConsoleSession session;
    private final PrintWriter out;
    private final RestaurantView view;
    private final WaiterOperations service;
    private final MenuCatalog catalog;
    public WaiterWorkspace(WaiterOperations service, MenuCatalog catalog, ConsoleSession session) {
        this.service = service; this.catalog = catalog;
        this.session = session; out = session.out(); view = new RestaurantView(session);
    }
    @Override public String label() { return "Waiter workspace"; }
    private void createOrder() throws IOException {
        while (true) {
            List<Integer> free = service.freeTables();
            if (free.isEmpty()) { out.println("No free tables. Complete an existing order before creating another."); return; }
            out.println("Free tables: " + free);
            try {
                int table = session.number("Choose table 1-20 (0/b cancel)");
                if (table == 0) { out.println("Input cancelled."); return; }
                Order order = service.createOrder(table);
                out.println("Created draft order #" + order.id()); return;
            } catch (IllegalArgumentException e) { out.println("Cannot select table: " + e.getMessage() + " Please choose again."); }
        }
    }
    @Override public boolean show() throws IOException {
        out.println("\n=== WAITER WORKSPACE ===");
        out.println("1 Create order | 2 Add item | 3 Edit quantity and note | 4 Remove item\n5 Submit order | 6 Confirm serving | 7 Checkout | 8 View order | 0/b Main menu | q Exit");
        String action = session.action("Waiter action");
        if (action.equals("0")) { return false; }
        if (action.equals("1")) { createOrder(); return true; }
        if (!Set.of("2", "3", "4", "5", "6", "7", "8").contains(action)) { out.println("Unknown action."); return true; }
        int id = session.number("Order ID");
        switch (action) {
            case "2" -> { view.showMenu(catalog.menu()); int dish = session.number("Dish ID"), qty = session.number("Quantity 1-99"); String note = session.ask("Note or Enter for none"); service.addItem(id, dish, qty, note); }
            case "3" -> { view.showOrder(service.order(id)); int line = session.number("Item line"), qty = session.number("Quantity 1-99"); String note = session.ask("Replacement note or Enter for none"); service.editItem(id, line, qty, note); }
            case "4" -> { view.showOrder(service.order(id)); service.removeItem(id, session.number("Item line")); }
            case "5" -> service.submit(id);
            case "6" -> service.confirmServing(id);
            case "7" -> { Order order = service.order(id); if (order.status() != OrderStatus.SERVED) throw new IllegalArgumentException("Only served orders can be paid."); view.showOrder(order); String answer = session.ask("Confirm payment received y/n"); if (answer.equalsIgnoreCase("n")) { out.println("Checkout cancelled; order unchanged."); return true; } if (!answer.equalsIgnoreCase("y")) throw new IllegalArgumentException("Enter y or n."); service.checkout(id, true); }
            case "8" -> { view.showOrder(service.order(id)); return true; }
            default -> throw new IllegalArgumentException("Unknown action.");
        }
        out.println("Saved successfully."); view.showOrder(service.order(id));
        return true;
    }
}
