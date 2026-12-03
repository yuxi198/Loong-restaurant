package edu.cjlu.loong.persistence;

import edu.cjlu.loong.model.MenuItem;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * JDBC implementation of {@link MenuDao} for the embedded Derby database.
 *
 * <p>Every statement is prepared: dish names and categories are user input and must never be
 * concatenated into SQL. The connection and its transaction are owned by the caller, so this class
 * never commits, rolls back or closes anything on its own.
 */
public final class DerbyMenuDao implements MenuDao {

    private static final String COLUMNS = "ITEM_ID, NAME, CATEGORY, PRICE, AVAILABLE";
    private static final String SELECT_ALL =
            "SELECT " + COLUMNS + " FROM MENU_ITEM ORDER BY ITEM_ID";
    private static final String SELECT_ONE =
            "SELECT " + COLUMNS + " FROM MENU_ITEM WHERE ITEM_ID = ?";
    private static final String INSERT =
            "INSERT INTO MENU_ITEM (ITEM_ID, NAME, CATEGORY, PRICE, AVAILABLE) VALUES (?, ?, ?, ?, ?)";
    private static final String UPDATE_PRICE = "UPDATE MENU_ITEM SET PRICE = ? WHERE ITEM_ID = ?";
    private static final String UPDATE_AVAILABILITY =
            "UPDATE MENU_ITEM SET AVAILABLE = ? WHERE ITEM_ID = ?";
    private static final String MAX_ID = "SELECT MAX(ITEM_ID) FROM MENU_ITEM";
    private static final String COUNT = "SELECT COUNT(*) FROM MENU_ITEM";
    private static final String DELETE = "DELETE FROM MENU_ITEM WHERE ITEM_ID = ?";

    private final Connection connection;

    public DerbyMenuDao(Connection connection) {
        this.connection = Objects.requireNonNull(connection, "connection");
    }

    @Override
    public List<MenuItem> findAll() throws IOException {
        try (PreparedStatement statement = connection.prepareStatement(SELECT_ALL);
             ResultSet rows = statement.executeQuery()) {
            List<MenuItem> dishes = new ArrayList<>();
            while (rows.next()) {
                dishes.add(read(rows));
            }
            return List.copyOf(dishes);
        } catch (SQLException e) {
            throw new IOException("Cannot read the menu from the database.", e);
        }
    }

    @Override
    public Optional<MenuItem> findById(int id) throws IOException {
        try (PreparedStatement statement = connection.prepareStatement(SELECT_ONE)) {
            statement.setInt(1, id);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(read(rows)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IOException("Cannot read dish " + id + " from the database.", e);
        }
    }

    @Override
    public void insert(MenuItem item) throws IOException {
        try (PreparedStatement statement = connection.prepareStatement(INSERT)) {
            statement.setInt(1, item.id());
            statement.setString(2, item.name());
            statement.setString(3, item.category());
            statement.setBigDecimal(4, item.price());
            statement.setBoolean(5, item.available());
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new IOException("Cannot add dish " + item.id() + " to the database.", e);
        }
    }

    @Override
    public void updatePrice(int id, BigDecimal price) throws IOException {
        try (PreparedStatement statement = connection.prepareStatement(UPDATE_PRICE)) {
            statement.setBigDecimal(1, price);
            statement.setInt(2, id);
            requireOneRow(statement.executeUpdate(), "price", id);
        } catch (SQLException e) {
            throw new IOException("Cannot change the price of dish " + id + ".", e);
        }
    }

    @Override
    public void updateAvailability(int id, boolean available) throws IOException {
        try (PreparedStatement statement = connection.prepareStatement(UPDATE_AVAILABILITY)) {
            statement.setBoolean(1, available);
            statement.setInt(2, id);
            requireOneRow(statement.executeUpdate(), "availability", id);
        } catch (SQLException e) {
            throw new IOException("Cannot change the availability of dish " + id + ".", e);
        }
    }

    @Override
    public void delete(int id) throws IOException {
        try (PreparedStatement statement = connection.prepareStatement(DELETE)) {
            statement.setInt(1, id);
            if (statement.executeUpdate() == 0) {
                throw new IOException("Dish " + id + " does not exist, so it was not deleted.");
            }
        } catch (SQLException e) {
            // 23503 is a referential integrity violation: ORDER_LINE still points at this dish, and
            // removing it would break the bill that quotes the dish name and price.
            if ("23503".equals(e.getSQLState())) {
                throw new IOException("Dish " + id + " appears on an existing order and cannot be deleted."
                        + " Mark it sold out instead, so old bills stay intact.", e);
            }
            throw new IOException("Cannot delete dish " + id + ".", e);
        }
    }

    @Override
    public int nextId() throws IOException {        try (PreparedStatement statement = connection.prepareStatement(MAX_ID);
             ResultSet rows = statement.executeQuery()) {
            return rows.next() ? rows.getInt(1) + 1 : 1;
        } catch (SQLException e) {
            throw new IOException("Cannot read the next dish ID.", e);
        }
    }

    /**
     * Inserts the sample menu when the table is still empty.
     *
     * <p>Seeding runs in one transaction: a failure half way through must not leave a partial menu
     * behind, because the next launch would then treat it as a complete one.
     */
    public void seedIfEmpty(List<MenuItem> defaults) throws IOException {
        if (count() > 0) {
            return;
        }
        boolean autoCommit;
        try {
            autoCommit = connection.getAutoCommit();
        } catch (SQLException e) {
            throw new IOException("Cannot inspect the database connection.", e);
        }
        try {
            connection.setAutoCommit(false);
            try {
                for (MenuItem dish : defaults) {
                    insert(dish);
                }
                connection.commit();
            } catch (SQLException | IOException failure) {
                connection.rollback();
                throw failure;
            } finally {
                connection.setAutoCommit(autoCommit);
            }
        } catch (SQLException e) {
            throw new IOException("Cannot seed the menu.", e);
        }
    }

    private int count() throws IOException {
        try (PreparedStatement statement = connection.prepareStatement(COUNT);
             ResultSet rows = statement.executeQuery()) {
            rows.next();
            return rows.getInt(1);
        } catch (SQLException e) {
            throw new IOException("Cannot count the menu rows.", e);
        }
    }

    private static void requireOneRow(int updated, String field, int id) throws IOException {
        if (updated == 0) {
            throw new IOException("Dish " + id + " does not exist, so its " + field + " was not changed.");
        }
    }

    private static MenuItem read(ResultSet rows) throws SQLException {
        return new MenuItem(rows.getInt("ITEM_ID"), rows.getString("NAME"), rows.getString("CATEGORY"),
                rows.getBigDecimal("PRICE"), rows.getBoolean("AVAILABLE"));
    }
}
