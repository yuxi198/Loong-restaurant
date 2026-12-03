package edu.cjlu.loong.service;
import edu.cjlu.loong.model.*;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.IntStream;
/** One cohesive order lifecycle shared by waiter and kitchen clients through separate ports. */
public final class OrderService implements WaiterOperations, KitchenOperations {
    private final StateStore store;
    private final MenuCatalog menuCatalog;
    private final Clock clock;
    public OrderService(StateStore store, MenuCatalog menuCatalog, Clock clock) {
        this.store = Objects.requireNonNull(store);
        this.menuCatalog = Objects.requireNonNull(menuCatalog);
        this.clock = Objects.requireNonNull(clock);
    }
    /** Snapshot-backed construction kept for the console UI and the existing tests. */
    public OrderService(StateStore store, Clock clock) {
        this(store, () -> store.snapshot().menu(), clock);
    }
    private List<MenuItem> menu() { return menuCatalog.menu(); }
    public List<Order> orders() { return store.snapshot().orders(); }
    public Order order(int id) { return orders().stream().filter(o -> o.id() == id).findFirst().orElseThrow(() -> new IllegalArgumentException("Order not found: " + id)); }
    private MenuItem dish(int id) { return menu().stream().filter(m -> m.id() == id).findFirst().orElseThrow(() -> new IllegalArgumentException("Dish not found: " + id)); }
    private void commit(RestaurantState candidate) throws IOException { store.update(ignored -> candidate); }
    private void replace(Order order) throws IOException {
        store.update(state -> new RestaurantState(state.menu(), state.orders().stream().map(o -> o.id() == order.id() ? order : o).toList(), state.nextOrderId()));
    }
    public List<Integer> freeTables() {
        return IntStream.rangeClosed(Order.MIN_TABLE, Order.MAX_TABLE)
            .filter(table -> orders().stream().noneMatch(o -> o.tableNumber() == table && o.active()))
            .boxed().toList();
    }
    public Order createOrder(int table) throws IOException {
        if (orders().stream().anyMatch(o -> o.tableNumber() == table && o.active())) throw new IllegalArgumentException("This table already has an unfinished order.");
        Order added = Order.draft(store.snapshot().nextOrderId(), table, LocalDateTime.now(clock));
        var copy = new ArrayList<>(orders()); copy.add(added);
        commit(new RestaurantState(menu(), copy, Math.addExact(store.snapshot().nextOrderId(), 1))); return added;
    }
    public void addItem(int orderId, int dishId, int quantity, String note) throws IOException {
        MenuItem m = dish(dishId);
        if (!m.available()) throw new IllegalArgumentException("This dish is unavailable.");
        replace(order(orderId).add(new OrderItem(m.id(), m.name(), m.price(), quantity, note)));
    }
    private int lineIndex(Order order, int line) {
        if (line < 1 || line > order.items().size()) throw new IllegalArgumentException("Item line does not exist.");
        return line - 1;
    }
    public void editItem(int id, int line, int quantity, String note) throws IOException {
        Order order = order(id); var copy = new ArrayList<>(order.items()); int index = lineIndex(order, line);
        OrderItem old = copy.get(index);
        copy.set(index, new OrderItem(old.dishId(), old.dishName(), old.unitPrice(), quantity, note));
        replace(order.withItems(copy));
    }
    public void removeItem(int id, int line) throws IOException {
        Order order = order(id); var copy = new ArrayList<>(order.items()); copy.remove(lineIndex(order, line)); replace(order.withItems(copy));
    }
    private void advance(int id, OrderStatus target) throws IOException { replace(order(id).advance(target, LocalDateTime.now(clock))); }
    public void submit(int id) throws IOException { advance(id, OrderStatus.PENDING); }
    public void startPreparing(int id) throws IOException { advance(id, OrderStatus.PREPARING); }
    public void markReady(int id) throws IOException { advance(id, OrderStatus.READY); }
    public void confirmServing(int id) throws IOException { advance(id, OrderStatus.SERVED); }
    public void checkout(int id, boolean paymentConfirmed) throws IOException {
        if (!paymentConfirmed) throw new IllegalArgumentException("Payment was not confirmed; order unchanged.");
        advance(id, OrderStatus.PAID);
    }
    public List<Order> kitchenQueue() {
        return orders().stream().filter(o -> o.status() == OrderStatus.PENDING || o.status() == OrderStatus.PREPARING)
            .sorted(Comparator.comparing(Order::submittedAt).thenComparingInt(Order::id)).toList();
    }
}
