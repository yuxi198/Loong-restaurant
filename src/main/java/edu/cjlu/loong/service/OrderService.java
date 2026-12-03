package edu.cjlu.loong.service;

import edu.cjlu.loong.model.MenuItem;
import edu.cjlu.loong.model.Order;
import edu.cjlu.loong.model.OrderItem;
import edu.cjlu.loong.model.OrderStatus;
import edu.cjlu.loong.persistence.OrderDao;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * One cohesive order lifecycle shared by the waiter and kitchen clients through separate ports.
 *
 * <p>Every rule is checked here before anything is written, and every write goes through
 * {@link OrderDao}. The reads exposed by {@link OrderQueries} cannot declare a checked exception,
 * so a storage failure surfaces as {@link UncheckedIOException} for the caller's error dialog;
 * the write methods report {@link IOException} directly.
 */
public final class OrderService implements WaiterOperations, KitchenOperations, OrderEvents, OrderHistory {

    private final OrderDao orderDao;
    private final MenuCatalog menuCatalog;
    private final Clock clock;
    /** Screens that want to know when an order changed; copy-on-write because listeners come and go. */
    private final List<OrderListener> listeners = new CopyOnWriteArrayList<>();

    public OrderService(OrderDao orderDao, MenuCatalog menuCatalog, Clock clock) {
        this.orderDao = Objects.requireNonNull(orderDao, "orderDao");
        this.menuCatalog = Objects.requireNonNull(menuCatalog, "menuCatalog");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public void addListener(OrderListener listener) {
        listeners.add(Objects.requireNonNull(listener, "listener"));
    }

    @Override
    public void removeListener(OrderListener listener) {
        listeners.remove(listener);
    }

    @Override
    public List<Order> orders() {
        return read("Cannot read the orders.", orderDao::findAll);
    }

    @Override
    public Order order(int id) {
        return read("Cannot read order " + id + ".", () -> require(id));
    }

    @Override
    public List<Integer> freeTables() {
        Set<Integer> occupied = orders().stream()
                .filter(Order::active)
                .map(Order::tableNumber)
                .collect(Collectors.toSet());
        return IntStream.rangeClosed(Order.MIN_TABLE, Order.MAX_TABLE)
                .filter(table -> !occupied.contains(table))
                .boxed()
                .toList();
    }

    @Override
    public Order createOrder(int table) throws IOException {
        if (table < Order.MIN_TABLE || table > Order.MAX_TABLE) {
            throw new IllegalArgumentException("Invalid table number (1-20): " + table);
        }
        if (orderDao.findActiveOrderIdAtTable(table).isPresent()) {
            throw new IllegalArgumentException("This table already has an unfinished order.");
        }
        Order draft = Order.draft(orderDao.nextId(), table, LocalDateTime.now(clock));
        orderDao.insert(draft);
        notifyChanged(draft.id());
        return draft;
    }

    @Override
    public void addItem(int orderId, int dishId, int quantity, String note) throws IOException {
        MenuItem dish = dish(dishId);
        if (!dish.available()) {
            throw new IllegalArgumentException("This dish is unavailable.");
        }
        Order order = require(orderId);
        Order updated = order.add(new OrderItem(dish.id(), dish.name(), dish.price(), quantity, note));
        orderDao.replaceLines(orderId, updated.items());
        notifyChanged(orderId);
    }

    @Override
    public void editItem(int id, int line, int quantity, String note) throws IOException {
        Order order = require(id);
        List<OrderItem> items = new ArrayList<>(order.items());
        int index = lineIndex(order, line);
        OrderItem existing = items.get(index);
        // The dish name and unit price stay as they were: a bill keeps the agreed price.
        items.set(index, new OrderItem(existing.dishId(), existing.dishName(), existing.unitPrice(),
                quantity, note));
        orderDao.replaceLines(id, order.withItems(items).items());
        notifyChanged(id);
    }

    @Override
    public void removeItem(int id, int line) throws IOException {
        Order order = require(id);
        List<OrderItem> items = new ArrayList<>(order.items());
        items.remove(lineIndex(order, line));
        orderDao.replaceLines(id, order.withItems(items).items());
        notifyChanged(id);
    }

    @Override
    public void submit(int id) throws IOException {
        advance(id, OrderStatus.PENDING);
    }

    @Override
    public void startPreparing(int id) throws IOException {
        advance(id, OrderStatus.PREPARING);
    }

    @Override
    public void markReady(int id) throws IOException {
        advance(id, OrderStatus.READY);
    }

    @Override
    public void confirmServing(int id) throws IOException {
        advance(id, OrderStatus.SERVED);
    }

    @Override
    public void checkout(int id, boolean paymentConfirmed) throws IOException {
        if (!paymentConfirmed) {
            throw new IllegalArgumentException("Payment was not confirmed; order unchanged.");
        }
        advance(id, OrderStatus.PAID);
    }

    @Override
    public List<Order> kitchenQueue() {
        return read("Cannot read the kitchen queue.",
                () -> orderDao.findByStatuses(List.of(OrderStatus.PENDING, OrderStatus.PREPARING)));
    }

    @Override
    public List<Order> paidOrders(Integer tableNumber, LocalDateTime from, LocalDateTime to) {
        return read("Cannot read the paid orders.",
                () -> orderDao.findPaid(tableNumber, from, to));
    }

    // ------------------------------------------------------------------ internals

    /** Applies a transition in the domain object first, so an illegal move never reaches the DAO. */
    private void advance(int id, OrderStatus target) throws IOException {
        Order next = require(id).advance(target, LocalDateTime.now(clock));
        orderDao.updateStatus(id, next.status(), next.submittedAt());
        notifyChanged(id);
    }

    /** Tells every registered screen that the order changed. Listeners run on the caller's thread. */
    private void notifyChanged(int orderId) {
        for (OrderListener listener : listeners) {
            listener.orderChanged(orderId);
        }
    }

    private Order require(int id) throws IOException {
        return orderDao.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Order not found: " + id));
    }

    private MenuItem dish(int id) {
        return menuCatalog.menu().stream()
                .filter(item -> item.id() == id)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Dish not found: " + id));
    }

    private static int lineIndex(Order order, int line) {
        if (line < 1 || line > order.items().size()) {
            throw new IllegalArgumentException("Item line does not exist.");
        }
        return line - 1;
    }

    private static <T> T read(String message, ReadAction<T> action) {
        try {
            return action.read();
        } catch (IOException e) {
            throw new UncheckedIOException(message, e);
        }
    }

    @FunctionalInterface
    private interface ReadAction<T> {
        T read() throws IOException;
    }
}
