package edu.cjlu.loong.model;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;

/** Entire consistent snapshot committed to one file. */
public record RestaurantState(List<MenuItem> menu, List<Order> orders, int nextOrderId) {
    public RestaurantState {
        menu = List.copyOf(menu); orders = List.copyOf(orders);
        if (menu.size() > 1000 || orders.size() > 10000) throw new IllegalArgumentException("Local storage capacity exceeded.");
        var dishes = new HashSet<Integer>();
        for (MenuItem item : menu) if (!dishes.add(item.id())) throw new IllegalArgumentException("Duplicate dish ID.");
        var ids = new HashSet<Integer>(); var occupied = new HashSet<Integer>(); int max = 0;
        for (Order order : orders) {
            if (!ids.add(order.id())) throw new IllegalArgumentException("Duplicate order ID.");
            if (order.active() && !occupied.add(order.tableNumber())) throw new IllegalArgumentException("Two active orders at one table.");
            for (OrderItem item : order.items()) if (!dishes.contains(item.dishId())) throw new IllegalArgumentException("Unknown dish in order.");
            max = Math.max(max, order.id());
        }
        if (nextOrderId <= max) throw new IllegalArgumentException("Invalid next order ID.");
    }
    public static RestaurantState initial() {
        return new RestaurantState(List.of(
            new MenuItem(1, "Kung Pao Chicken", "Main", new BigDecimal("32.00"), true),
            new MenuItem(2, "Tomato and Egg", "Main", new BigDecimal("18.00"), true),
            new MenuItem(3, "Fried Noodles", "Main", new BigDecimal("16.00"), true),
            new MenuItem(4, "Steamed Rice", "Side", new BigDecimal("3.00"), true),
            new MenuItem(5, "Green Tea", "Drink", new BigDecimal("6.00"), true),
            new MenuItem(6, "Orange Juice", "Drink", new BigDecimal("8.00"), false)), List.of(), 1);
    }
}
