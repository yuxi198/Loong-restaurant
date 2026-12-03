package edu.cjlu.loong.service;

import edu.cjlu.loong.model.MenuItem;
import edu.cjlu.loong.model.RestaurantState;
import edu.cjlu.loong.persistence.MenuDao;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Adapter that keeps the original snapshot storage behind {@link MenuDao}.
 *
 * <p>It serves two purposes while the database layer is introduced: the console UI and the
 * existing regression tests keep working unchanged, and {@link MenuService} no longer needs to
 * know which storage it talks to. Once order persistence also moves to JDBC this adapter and the
 * snapshot itself can be deleted.
 */
public final class StateStoreMenuDao implements MenuDao {

    private final StateStore store;

    public StateStoreMenuDao(StateStore store) {
        this.store = Objects.requireNonNull(store, "store");
    }

    @Override
    public List<MenuItem> findAll() {
        return store.snapshot().menu();
    }

    @Override
    public Optional<MenuItem> findById(int id) {
        return findAll().stream().filter(dish -> dish.id() == id).findFirst();
    }

    @Override
    public void insert(MenuItem item) throws IOException {
        List<MenuItem> menu = new ArrayList<>(findAll());
        menu.add(item);
        store.update(state -> new RestaurantState(menu, state.orders(), state.nextOrderId()));
    }

    @Override
    public void updatePrice(int id, BigDecimal price) throws IOException {
        replace(id, dish -> dish.withPrice(price));
    }

    @Override
    public void updateAvailability(int id, boolean available) throws IOException {
        replace(id, dish -> dish.withAvailability(available));
    }

    @Override
    public int nextId() {
        return findAll().stream().mapToInt(MenuItem::id).max().orElse(0) + 1;
    }

    private void replace(int id, java.util.function.UnaryOperator<MenuItem> change) throws IOException {
        boolean[] found = {false};
        List<MenuItem> menu = findAll().stream()
                .map(dish -> {
                    if (dish.id() != id) {
                        return dish;
                    }
                    found[0] = true;
                    return change.apply(dish);
                })
                .toList();
        if (!found[0]) {
            throw new IOException("Dish " + id + " does not exist.");
        }
        store.update(state -> new RestaurantState(menu, state.orders(), state.nextOrderId()));
    }
}
