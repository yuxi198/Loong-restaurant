package edu.cjlu.loong.ui;
import edu.cjlu.loong.model.*;
import edu.cjlu.loong.service.*;
import java.io.*;
import java.math.BigDecimal;
import java.util.*;
/** Interaction for the menu and administration only. */
public final class MenuWorkspace implements Workspace {
    private final ConsoleSession session;
    private final PrintWriter out;
    private final RestaurantView view;
    private final MenuAdministration service;
    public MenuWorkspace(MenuAdministration service, ConsoleSession session) {
        this.service = service;
        this.session = session; out = session.out(); view = new RestaurantView(session);
    }
    @Override public String label() { return "Menu and administration"; }
    @Override public boolean show() throws IOException {
        out.println("\n=== MENU AND ADMINISTRATION WORKSPACE ===");
        view.showMenu(service.menu()); out.println("1 Add dish | 2 Change price | 3 Set availability | 0/b Main menu | q Exit");
        switch (session.action("Menu action")) {
            case "1" -> { String name = session.ask("Dish name"), category = selectCategory(); BigDecimal price = session.money("Price CNY"); service.addDish(name, category, price); out.println("Dish saved."); }
            case "2" -> { int id = session.number("Dish ID"); BigDecimal price = session.money("New price CNY"); service.changePrice(id, price); out.println("Price saved. Existing item prices are retained."); }
            case "3" -> { int id = session.number("Dish ID"); String answer = session.ask("Available y/n"); if (!answer.equalsIgnoreCase("y") && !answer.equalsIgnoreCase("n")) throw new IllegalArgumentException("Enter y or n."); service.setAvailability(id, answer.equalsIgnoreCase("y")); out.println("Availability saved."); }
            case "0" -> { return false; } default -> out.println("Unknown action.");
        }
        return true;
    }
    private String selectCategory() {
        // Keep established categories available when loading earlier user data.
        Set<String> known = new LinkedHashSet<>(List.of("Main", "Side", "Drink"));
        service.menu().stream().map(MenuItem::category).sorted().forEach(known::add);
        List<String> categories = List.copyOf(known);
        while (true) {
            out.println("Available categories:");
            for (int i = 0; i < categories.size(); i++) out.printf("%d %s%n", i + 1, categories.get(i));
            try {
                int choice = session.number("Category number (0/b cancel)");
                if (choice == 0) throw new ConsoleSession.Back();
                if (choice >= 1 && choice <= categories.size()) return categories.get(choice - 1);
                out.println("Choose one of the listed category numbers.");
            } catch (IllegalArgumentException e) { out.println(e.getMessage()); }
        }
    }
}
