package edu.cjlu.loong.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * Sample dishes written into an empty menu on first launch, so the application is usable
 * without any manual data setup.
 */
public final class SampleMenu {

    private SampleMenu() {
    }

    public static List<MenuItem> dishes() {
        return List.of(
                new MenuItem(1, "Kung Pao Chicken", "Main", new BigDecimal("32.00"), true),
                new MenuItem(2, "Tomato and Egg", "Main", new BigDecimal("18.00"), true),
                new MenuItem(3, "Fried Noodles", "Main", new BigDecimal("16.00"), true),
                new MenuItem(4, "Steamed Rice", "Side", new BigDecimal("3.00"), true),
                new MenuItem(5, "Green Tea", "Drink", new BigDecimal("6.00"), true),
                new MenuItem(6, "Orange Juice", "Drink", new BigDecimal("8.00"), false));
    }
}
