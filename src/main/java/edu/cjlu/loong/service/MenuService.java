package edu.cjlu.loong.service;
import edu.cjlu.loong.model.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.*;
/** Menu administration only; order price snapshots are never rewritten. */
public final class MenuService implements MenuAdministration {
    private final StateStore store;
    public MenuService(StateStore store) { this.store = Objects.requireNonNull(store); }
    public List<MenuItem> menu() { return store.snapshot().menu(); }
    private List<Order> orders() { return store.snapshot().orders(); }
    private MenuItem dish(int id) { return menu().stream().filter(m -> m.id() == id).findFirst().orElseThrow(() -> new IllegalArgumentException("Dish not found: " + id)); }
    private void commit(RestaurantState candidate) throws IOException { store.update(ignored -> candidate); }
    public void addDish(String name, String category, BigDecimal price) throws IOException {
        int id = menu().stream().mapToInt(MenuItem::id).max().orElse(0) + 1;
        var copy = new ArrayList<>(menu()); copy.add(new MenuItem(id, name, category, price, true));
        commit(new RestaurantState(copy, orders(), store.snapshot().nextOrderId()));
    }
    public void changePrice(int id, BigDecimal price) throws IOException {
        MenuItem updated = dish(id).withPrice(price);
        commit(new RestaurantState(menu().stream().map(m -> m.id() == id ? updated : m).toList(), orders(), store.snapshot().nextOrderId()));
    }
    public void setAvailability(int id, boolean available) throws IOException {
        MenuItem updated = dish(id).withAvailability(available);
        commit(new RestaurantState(menu().stream().map(m -> m.id() == id ? updated : m).toList(), orders(), store.snapshot().nextOrderId()));
    }
}
