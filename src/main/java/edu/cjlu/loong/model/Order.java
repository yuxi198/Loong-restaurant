package edu.cjlu.loong.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** State changes return new values so failed persistence never partly mutates an order. */
public record Order(int id, int tableNumber, OrderStatus status, LocalDateTime createdAt,
                    LocalDateTime submittedAt, List<OrderItem> items) {
    public static final int MIN_TABLE = 1, MAX_TABLE = 20;
    public Order {
        if (id < 1 || tableNumber < MIN_TABLE || tableNumber > MAX_TABLE) throw new IllegalArgumentException("Invalid order or table number (1-20).");
        Objects.requireNonNull(status); Objects.requireNonNull(createdAt);
        items = List.copyOf(items);
        if (items.size() > 100) throw new IllegalArgumentException("An order supports at most 100 item lines.");
        if (status != OrderStatus.DRAFT && (submittedAt == null || items.isEmpty()))
            throw new IllegalArgumentException("Submitted orders require a submission time and items.");
        if (status == OrderStatus.DRAFT && submittedAt != null) throw new IllegalArgumentException("Draft cannot have a submission time.");
        if (submittedAt != null && submittedAt.isBefore(createdAt)) throw new IllegalArgumentException("Invalid submission time.");
    }
    public static Order draft(int id, int table, LocalDateTime time) { return new Order(id, table, OrderStatus.DRAFT, time, null, List.of()); }
    public boolean active() { return status != OrderStatus.PAID; }
    public BigDecimal total() { return items.stream().map(OrderItem::subtotal).reduce(new BigDecimal("0.00"), BigDecimal::add); }
    public Order withItems(List<OrderItem> replacement) {
        if (status != OrderStatus.DRAFT) throw new IllegalArgumentException("Only draft orders can be edited.");
        return new Order(id, tableNumber, status, createdAt, null, replacement);
    }
    public Order add(OrderItem item) { var copy = new ArrayList<>(items); copy.add(item); return withItems(copy); }
    public Order advance(OrderStatus target, LocalDateTime time) {
        if (target != status.next()) throw new IllegalArgumentException("Invalid transition: " + status + " -> " + target);
        if (items.isEmpty()) throw new IllegalArgumentException("An empty order cannot be submitted.");
        return new Order(id, tableNumber, target, createdAt, status == OrderStatus.DRAFT ? time : submittedAt, items);
    }
}
