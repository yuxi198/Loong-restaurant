package edu.cjlu.loong.ui;
import edu.cjlu.loong.model.*;
import edu.cjlu.loong.service.*;
import java.io.*;
import java.math.BigDecimal;
import java.util.*;
/** Interaction for the kitchen workspace only. */
public final class KitchenWorkspace implements Workspace {
    private final ConsoleSession session;
    private final PrintWriter out;
    private final RestaurantView view;
    private final KitchenOperations service;
    public KitchenWorkspace(KitchenOperations service, ConsoleSession session) {
        this.service = service;
        this.session = session; out = session.out(); view = new RestaurantView(session);
    }
    @Override public String label() { return "Kitchen workspace"; }
    @Override public boolean show() throws IOException {
        out.println("\n=== KITCHEN WORKSPACE ===");
        out.println("KITCHEN QUEUE (submission time, then order ID)"); view.showOrders(service.kitchenQueue());
        out.println("1 Start preparing | 2 Mark ready to serve | 0/b Main menu | q Exit");
        switch (session.action("Kitchen action")) {
            case "1" -> { Integer id = selectKitchenOrder(OrderStatus.PENDING, "start preparing"); if (id != null) { service.startPreparing(id); out.println("Order #" + id + " is PREPARING."); } }
            case "2" -> { Integer id = selectKitchenOrder(OrderStatus.PREPARING, "mark ready to serve"); if (id != null) { service.markReady(id); out.println("Order #" + id + " is READY."); } }
            case "0" -> { return false; } default -> out.println("Unknown action.");
        }
        return true;
    }
    private Integer selectKitchenOrder(OrderStatus required, String operation) {
        while (true) {
            List<Order> eligible = service.kitchenQueue().stream().filter(o -> o.status() == required).toList();
            if (eligible.isEmpty()) { out.println("No " + required + " orders available to " + operation + "."); return null; }
            out.println("Eligible orders to " + operation + " (" + required + "):"); view.showOrders(eligible);
            out.println("Selectable order IDs: " + eligible.stream().map(Order::id).toList());
            try {
                int id = session.number("Choose order ID (0/b cancel)");
                if (id == 0) { out.println("Input cancelled."); return null; }
                if (eligible.stream().anyMatch(o -> o.id() == id)) return id;
                out.println("Choose one of the listed order IDs; the order must be " + required + ".");
            } catch (IllegalArgumentException e) { out.println(e.getMessage()); }
        }
    }
}
