package edu.cjlu.loong.fake;

import edu.cjlu.loong.model.MenuItem;
import edu.cjlu.loong.persistence.MenuDao;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.UnaryOperator;

/**
 * In-memory {@link MenuDao} for business-rule tests.
 *
 * <p>Those tests are about the rules, not about SQL; the statements themselves are exercised by
 * {@code MenuDaoTest} against a real embedded database. Keeping the rules on a fake also keeps
 * them fast, and lets a test simulate a storage failure by overriding one method.
 */
public class InMemoryMenuDao implements MenuDao {

    private final Map<Integer, MenuItem> dishes = new TreeMap<>();

    public InMemoryMenuDao() {
    }

    public InMemoryMenuDao(List<MenuItem> initial) {
        initial.forEach(dish -> dishes.put(dish.id(), dish));
    }

    @Override
    public List<MenuItem> findAll() {
        return List.copyOf(dishes.values());
    }

    @Override
    public Optional<MenuItem> findById(int id) {
        return Optional.ofNullable(dishes.get(id));
    }

    @Override
    public void insert(MenuItem item) throws IOException {
        dishes.put(item.id(), item);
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
        return dishes.keySet().stream().mapToInt(Integer::intValue).max().orElse(0) + 1;
    }

    @Override
    public void delete(int id) throws IOException {
        if (dishes.remove(id) == null) {
            throw new IOException("Dish " + id + " does not exist, so it was not deleted.");
        }
    }

    private void replace(int id, UnaryOperator<MenuItem> change) throws IOException {
        MenuItem current = dishes.get(id);
        if (current == null) {
            throw new IOException("Dish " + id + " does not exist.");
        }
        dishes.put(id, change.apply(current));
    }
}
