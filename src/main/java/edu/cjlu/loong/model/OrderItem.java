package edu.cjlu.loong.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Immutable item snapshot: changing the menu cannot rewrite a customer's bill. */
public record OrderItem(int dishId, String dishName, BigDecimal unitPrice, int quantity, String note) {
    public OrderItem {
        if (dishId < 1) throw new IllegalArgumentException("Invalid dish ID.");
        dishName = MenuItem.requireText(dishName, "Dish name", 80);
        if (unitPrice == null || unitPrice.signum() <= 0 || unitPrice.compareTo(new BigDecimal("100000")) > 0)
            throw new IllegalArgumentException("Invalid unit price.");
        try { unitPrice = unitPrice.setScale(2, RoundingMode.UNNECESSARY); }
        catch (ArithmeticException e) { throw new IllegalArgumentException("Invalid price precision."); }
        if (quantity < 1 || quantity > 99) throw new IllegalArgumentException("Quantity must be 1-99.");
        if (note == null) note = "";
        if (note.length() > 200 || note.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("Notes must be at most 200 printable characters.");
        note = note.strip();
    }
    public BigDecimal subtotal() { return unitPrice.multiply(BigDecimal.valueOf(quantity)); }
}
