package edu.cjlu.loong.service;

import edu.cjlu.loong.model.MenuItem;
import edu.cjlu.loong.persistence.MenuDao;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * Menu administration only; order price snapshots are never rewritten.
 *
 * <p>All storage goes through {@link MenuDao}, so the same rules apply whatever the storage is.
 */
public final class MenuService implements MenuAdministration {

    private final MenuDao menu;

    public MenuService(MenuDao menu) {
        this.menu = Objects.requireNonNull(menu, "menu");
    }

    @Override
    public List<MenuItem> menu() {
        try {
            return menu.findAll();
        } catch (IOException e) {
            // MenuCatalog is a read-only port used by the UI; a storage failure is not a business
            // result, so it is reported as unchecked and handled by the caller's error dialog.
            throw new UncheckedIOException("Cannot read the menu.", e);
        }
    }

    @Override
    public void addDish(String name, String category, BigDecimal price) throws IOException {
        MenuItem dish = new MenuItem(menu.nextId(), name, category, price, true);
        menu.insert(dish);
    }

    @Override
    public void changePrice(int id, BigDecimal price) throws IOException {
        MenuItem updated = dish(id).withPrice(price);
        menu.updatePrice(id, updated.price());
    }

    @Override
    public void setAvailability(int id, boolean available) throws IOException {
        MenuItem updated = dish(id).withAvailability(available);
        menu.updateAvailability(id, updated.available());
    }

    @Override
    public void deleteDish(int id) throws IOException {
        // Existence is checked first, so a missing dish is a rule violation rather than a storage
        // failure. A dish still quoted by an order is rejected by the DAO with a clear message.
        dish(id);
        menu.delete(id);
    }

    private MenuItem dish(int id) {
        return menu().stream()
                .filter(item -> item.id() == id)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Dish not found: " + id));
    }
}
