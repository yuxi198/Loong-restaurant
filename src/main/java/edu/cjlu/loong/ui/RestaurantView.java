package edu.cjlu.loong.ui;
import edu.cjlu.loong.model.*;
import java.io.PrintWriter;
import java.util.*;
/** Formats model values without querying or changing application state. */
public final class RestaurantView {
    private final PrintWriter out;
    public RestaurantView(ConsoleSession session) { out = session.out(); }
    public void showMenu(List<MenuItem> menu) {
        menu.stream().sorted(Comparator.comparing(MenuItem::category).thenComparingInt(MenuItem::id)).forEach(m ->
            out.printf(Locale.ROOT, "%d | %s | %s | CNY %s | %s%n", m.id(), m.category(), m.name(), m.price(), m.available() ? "Available" : "Unavailable"));
    }
    public void showOrders(List<Order> orders) { if (orders.isEmpty()) out.println("No matching orders."); else orders.forEach(this::showOrder); }
    public void showOrder(Order order) {
        out.printf("Order #%d | Table %d | %s | Submitted %s%n", order.id(), order.tableNumber(), order.status(), order.submittedAt() == null ? "not submitted" : order.submittedAt());
        for (int i = 0; i < order.items().size(); i++) { OrderItem item = order.items().get(i); out.printf("  %d. %s x%d @ CNY %s = %s | Note: %s%n", i + 1, item.dishName(), item.quantity(), item.unitPrice(), item.subtotal(), item.note()); }
        out.println("Total CNY " + order.total());
    }
}
