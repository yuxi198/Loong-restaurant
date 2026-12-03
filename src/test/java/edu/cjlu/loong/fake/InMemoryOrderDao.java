package edu.cjlu.loong.fake;

import edu.cjlu.loong.model.Order;
import edu.cjlu.loong.model.OrderItem;
import edu.cjlu.loong.model.OrderStatus;
import edu.cjlu.loong.persistence.OrderDao;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * In-memory {@link OrderDao} for business-rule tests.
 *
 * <p>It keeps the same aggregate semantics as {@code DerbyOrderDao} — a stored order always comes
 * back with its lines — without a database. SQL and transactions are covered by
 * {@code OrderDaoTest} instead.
 */
public class InMemoryOrderDao implements OrderDao {

    private final Map<Integer, Order> orders = new TreeMap<>();
    private int nextId = 1;

    @Override
    public Optional<Order> findById(int id) {
        return Optional.ofNullable(orders.get(id));
    }

    @Override
    public List<Order> findAll() {
        return List.copyOf(orders.values());
    }

    @Override
    public List<Order> findByStatuses(Collection<OrderStatus> statuses) {
        List<Order> matching = new ArrayList<>();
        for (Order order : orders.values()) {
            if (statuses.contains(order.status())) {
                matching.add(order);
            }
        }
        matching.sort(Comparator
                .comparing(Order::submittedAt, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparingInt(Order::id));
        return List.copyOf(matching);
    }

    @Override
    public List<Order> findPaid(Integer tableNumber, LocalDateTime from, LocalDateTime to) {
        return orders.values().stream()
                .filter(order -> order.status() == OrderStatus.PAID)
                .filter(order -> tableNumber == null || order.tableNumber() == tableNumber)
                .filter(order -> from == null || !order.submittedAt().isBefore(from))
                .filter(order -> to == null || order.submittedAt().isBefore(to))
                .sorted(Comparator.comparing(Order::submittedAt).reversed()
                        .thenComparing(Comparator.comparingInt(Order::id).reversed()))
                .toList();
    }

    @Override
    public Optional<Integer> findActiveOrderIdAtTable(int tableNumber) {
        return orders.values().stream()
                .filter(order -> order.tableNumber() == tableNumber && order.active())
                .map(Order::id)
                .findFirst();
    }

    @Override
    public void insert(Order order) throws IOException {
        orders.put(order.id(), order);
    }

    @Override
    public void updateStatus(int orderId, OrderStatus status, LocalDateTime submittedAt)
            throws IOException {
        Order current = require(orderId);
        orders.put(orderId, new Order(current.id(), current.tableNumber(), status,
                current.createdAt(), submittedAt, current.items()));
    }

    @Override
    public void replaceLines(int orderId, List<OrderItem> items) throws IOException {
        Order current = require(orderId);
        orders.put(orderId, new Order(current.id(), current.tableNumber(), current.status(),
                current.createdAt(), current.submittedAt(), items));
    }

    @Override
    public int nextId() {
        return nextId++;
    }

    private Order require(int orderId) throws IOException {
        Order current = orders.get(orderId);
        if (current == null) {
            throw new IOException("Order " + orderId + " does not exist.");
        }
        return current;
    }
}
