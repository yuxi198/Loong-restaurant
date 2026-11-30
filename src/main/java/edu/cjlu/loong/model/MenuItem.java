package edu.cjlu.loong.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** A menu definition. Orders keep their own price/name snapshot. */
public record MenuItem(int id, String name, String category, BigDecimal price, boolean available) {
    public MenuItem {
        if (id < 1) throw new IllegalArgumentException("Dish ID must be positive.");
        name = requireText(name, "Dish name", 80);
        category = requireText(category, "Category", 40);
        if (price == null || price.signum() <= 0 || price.compareTo(new BigDecimal("100000")) > 0)
            throw new IllegalArgumentException("Price must be between 0.01 and 100000.00.");
        try { price = price.setScale(2, RoundingMode.UNNECESSARY); }
        catch (ArithmeticException e) { throw new IllegalArgumentException("Price may have at most two decimal places."); }
    }
    public MenuItem withPrice(BigDecimal newPrice) { return new MenuItem(id, name, category, newPrice, available); }
    public MenuItem withAvailability(boolean value) { return new MenuItem(id, name, category, price, value); }
    public static String requireText(String text, String label, int max) {
        if (text == null || text.isBlank() || text.strip().length() > max || text.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException(label + " must contain 1-" + max + " printable characters.");
        return text.strip();
    }
}
