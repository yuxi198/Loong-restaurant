package edu.cjlu.loong.persistence;

import edu.cjlu.loong.model.Order;
import edu.cjlu.loong.model.OrderItem;
import edu.cjlu.loong.model.OrderStatus;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * JDBC implementation of {@link OrderDao} for the embedded Derby database.
 *
 * <p>Every statement is prepared and names its columns explicitly, so a later schema change cannot
 * silently reorder the mapping. Like {@link DerbyMenuDao} this class never closes the shared
 * connection; the operations that write more than one row own a transaction and restore the
 * connection's previous auto-commit setting before returning.
 */
public final class DerbyOrderDao implements OrderDao {

    private static final String ORDER_COLUMNS = "ORDER_ID, TABLE_NO, STATUS, CREATED_AT, SUBMITTED_AT";
    private static final String LINE_COLUMNS = "LINE_NO, ITEM_ID, DISH_NAME, UNIT_PRICE, QUANTITY, NOTE";

    private static final String SELECT_ALL =
            "SELECT " + ORDER_COLUMNS + " FROM ORDERS ORDER BY ORDER_ID";
    private static final String SELECT_ONE =
            "SELECT " + ORDER_COLUMNS + " FROM ORDERS WHERE ORDER_ID = ?";
    private static final String SELECT_BY_STATUS =
            "SELECT " + ORDER_COLUMNS + " FROM ORDERS WHERE STATUS = ? ORDER BY SUBMITTED_AT, ORDER_ID";
    private static final String SELECT_ACTIVE_AT_TABLE =
            "SELECT ORDER_ID FROM ORDERS WHERE TABLE_NO = ? AND STATUS <> ?";
    private static final String INSERT_ORDER =
            "INSERT INTO ORDERS (" + ORDER_COLUMNS + ") VALUES (?, ?, ?, ?, ?)";
    private static final String UPDATE_STATUS =
            "UPDATE ORDERS SET STATUS = ?, SUBMITTED_AT = ? WHERE ORDER_ID = ?";
    private static final String SELECT_LINES =
            "SELECT " + LINE_COLUMNS + " FROM ORDER_LINE WHERE ORDER_ID = ? ORDER BY LINE_NO";
    private static final String INSERT_LINE =
            "INSERT INTO ORDER_LINE (ORDER_ID, LINE_NO, ITEM_ID, DISH_NAME, UNIT_PRICE, QUANTITY, NOTE)"
                    + " VALUES (?, ?, ?, ?, ?, ?, ?)";
    private static final String DELETE_LINES = "DELETE FROM ORDER_LINE WHERE ORDER_ID = ?";
    private static final String NEXT_ID = "VALUES NEXT VALUE FOR ORDER_SEQ";

    private final Connection connection;

    public DerbyOrderDao(Connection connection) {
        this.connection = Objects.requireNonNull(connection, "connection");
    }

    @Override
    public Optional<Order> findById(int id) throws IOException {
        List<Header> headers = readHeaders(SELECT_ONE, statement -> statement.setInt(1, id),
                "Cannot read order " + id + " from the database.");
        return headers.isEmpty() ? Optional.empty() : Optional.of(toOrder(headers.get(0)));
    }

    @Override
    public List<Order> findAll() throws IOException {
        List<Header> headers = readHeaders(SELECT_ALL, statement -> { },
                "Cannot read the orders from the database.");
        List<Order> orders = new ArrayList<>(headers.size());
        for (Header header : headers) {
            orders.add(toOrder(header));
        }
        return List.copyOf(orders);
    }

    @Override
    public List<Order> findByStatuses(Collection<OrderStatus> statuses) throws IOException {
        Objects.requireNonNull(statuses, "statuses");
        List<Header> headers = new ArrayList<>();
        for (OrderStatus status : statuses) {
            headers.addAll(readHeaders(SELECT_BY_STATUS,
                    statement -> statement.setString(1, status.name()),
                    "Cannot read orders with status " + status + "."));
        }
        headers.sort(Header.ORDERING);
        return toOrders(headers);
    }

    @Override
    public List<Order> findPaid(Integer tableNumber, LocalDateTime from, LocalDateTime to)
            throws IOException {
        // Only the shape of the statement varies, never the user's data: every value stays bound.
        StringBuilder sql = new StringBuilder(
                "SELECT " + ORDER_COLUMNS + " FROM ORDERS WHERE STATUS = ?");
        if (tableNumber != null) {
            sql.append(" AND TABLE_NO = ?");
        }
        if (from != null) {
            sql.append(" AND SUBMITTED_AT >= ?");
        }
        if (to != null) {
            sql.append(" AND SUBMITTED_AT < ?");
        }
        sql.append(" ORDER BY SUBMITTED_AT DESC, ORDER_ID DESC");

        List<Header> headers = readHeaders(sql.toString(), statement -> {
            int index = 1;
            statement.setString(index++, OrderStatus.PAID.name());
            if (tableNumber != null) {
                statement.setInt(index++, tableNumber);
            }
            if (from != null) {
                statement.setTimestamp(index++, Timestamp.valueOf(from));
            }
            if (to != null) {
                statement.setTimestamp(index, Timestamp.valueOf(to));
            }
        }, "Cannot read the paid orders.");
        return toOrders(headers);
    }

    private List<Order> toOrders(List<Header> headers) throws IOException {
        List<Order> orders = new ArrayList<>(headers.size());
        for (Header header : headers) {
            orders.add(toOrder(header));
        }
        return List.copyOf(orders);
    }

    @Override
    public Optional<Integer> findActiveOrderIdAtTable(int tableNumber) throws IOException {        try (PreparedStatement statement = connection.prepareStatement(SELECT_ACTIVE_AT_TABLE)) {
            statement.setInt(1, tableNumber);
            statement.setString(2, OrderStatus.PAID.name());
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(rows.getInt(1)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IOException("Cannot check whether table " + tableNumber + " is occupied.", e);
        }
    }

    @Override
    public void insert(Order order) throws IOException {
        Objects.requireNonNull(order, "order");
        inTransaction(() -> {
            try (PreparedStatement statement = connection.prepareStatement(INSERT_ORDER)) {
                statement.setInt(1, order.id());
                statement.setInt(2, order.tableNumber());
                statement.setString(3, order.status().name());
                statement.setTimestamp(4, Timestamp.valueOf(order.createdAt()));
                setNullableTimestamp(statement, 5, order.submittedAt());
                statement.executeUpdate();
            }
            writeLines(order.id(), order.items());
            return null;
        }, "Cannot store order " + order.id() + ".");
    }

    @Override
    public void updateStatus(int orderId, OrderStatus status, LocalDateTime submittedAt) throws IOException {
        Objects.requireNonNull(status, "status");
        try (PreparedStatement statement = connection.prepareStatement(UPDATE_STATUS)) {
            statement.setString(1, status.name());
            setNullableTimestamp(statement, 2, submittedAt);
            statement.setInt(3, orderId);
            if (statement.executeUpdate() == 0) {
                throw new IOException("Order " + orderId + " does not exist, so its status was not changed.");
            }
        } catch (SQLException e) {
            throw new IOException("Cannot change the status of order " + orderId + ".", e);
        }
    }

    @Override
    public void replaceLines(int orderId, List<OrderItem> items) throws IOException {
        Objects.requireNonNull(items, "items");
        inTransaction(() -> {
            try (PreparedStatement statement = connection.prepareStatement(DELETE_LINES)) {
                statement.setInt(1, orderId);
                statement.executeUpdate();
            }
            writeLines(orderId, items);
            return null;
        }, "Cannot replace the items of order " + orderId + ".");
    }

    @Override
    public int nextId() throws IOException {
        try (PreparedStatement statement = connection.prepareStatement(NEXT_ID);
             ResultSet rows = statement.executeQuery()) {
            rows.next();
            return rows.getInt(1);
        } catch (SQLException e) {
            throw new IOException("Cannot read the next order number.", e);
        }
    }

    // ------------------------------------------------------------------ internals

    /** Runs a unit of work in its own transaction and restores the previous auto-commit setting. */
    private <T> T inTransaction(SqlWork<T> work, String failureMessage) throws IOException {
        boolean previousAutoCommit;
        try {
            previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
        } catch (SQLException e) {
            throw new IOException(failureMessage, e);
        }
        try {
            T result = work.run();
            connection.commit();
            return result;
        } catch (SQLException | IOException | RuntimeException failure) {
            rollbackQuietly();
            if (failure instanceof IOException io) {
                throw io;
            }
            if (failure instanceof SQLException sql) {
                throw new IOException(failureMessage, sql);
            }
            throw (RuntimeException) failure;
        } finally {
            restoreAutoCommit(previousAutoCommit);
        }
    }

    private void rollbackQuietly() {
        try {
            connection.rollback();
        } catch (SQLException ignored) {
            // The original failure is the one worth reporting.
        }
    }

    private void restoreAutoCommit(boolean previousAutoCommit) {
        try {
            connection.setAutoCommit(previousAutoCommit);
        } catch (SQLException ignored) {
            // Leaving auto-commit off would break later statements, but the transaction is over.
        }
    }

    private void writeLines(int orderId, List<OrderItem> items) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(INSERT_LINE)) {
            int lineNumber = 1;
            for (OrderItem item : items) {
                statement.setInt(1, orderId);
                statement.setInt(2, lineNumber++);
                statement.setInt(3, item.dishId());
                statement.setString(4, item.dishName());
                statement.setBigDecimal(5, item.unitPrice());
                statement.setInt(6, item.quantity());
                statement.setString(7, item.note());
                statement.addBatch();
            }
            if (!items.isEmpty()) {
                statement.executeBatch();
            }
        }
    }

    private List<Header> readHeaders(String sql, StatementBinder binder, String failureMessage)
            throws IOException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            binder.bind(statement);
            try (ResultSet rows = statement.executeQuery()) {
                List<Header> headers = new ArrayList<>();
                while (rows.next()) {
                    headers.add(new Header(
                            rows.getInt("ORDER_ID"),
                            rows.getInt("TABLE_NO"),
                            OrderStatus.valueOf(rows.getString("STATUS")),
                            rows.getTimestamp("CREATED_AT").toLocalDateTime(),
                            toLocalDateTime(rows.getTimestamp("SUBMITTED_AT"))));
                }
                return headers;
            }
        } catch (SQLException e) {
            throw new IOException(failureMessage, e);
        }
    }

    /** Loads the lines and builds the aggregate; the header alone is not a valid order. */
    private Order toOrder(Header header) throws IOException {
        List<OrderItem> items = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(SELECT_LINES)) {
            statement.setInt(1, header.id());
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    items.add(new OrderItem(
                            rows.getInt("ITEM_ID"),
                            rows.getString("DISH_NAME"),
                            rows.getBigDecimal("UNIT_PRICE"),
                            rows.getInt("QUANTITY"),
                            rows.getString("NOTE")));
                }
            }
        } catch (SQLException e) {
            throw new IOException("Cannot read the items of order " + header.id() + ".", e);
        }
        return new Order(header.id(), header.table(), header.status(), header.createdAt(),
                header.submittedAt(), items);
    }

    private static void setNullableTimestamp(PreparedStatement statement, int index,
                                             LocalDateTime value) throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.TIMESTAMP);
        } else {
            statement.setTimestamp(index, Timestamp.valueOf(value));
        }
    }

    private static LocalDateTime toLocalDateTime(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }

    private record Header(int id, int table, OrderStatus status, LocalDateTime createdAt,
                          LocalDateTime submittedAt) {
        /** Ordered like the kitchen queue: earliest submission first, then ID for stability. */
        static final java.util.Comparator<Header> ORDERING =
                java.util.Comparator.comparing(Header::submittedAt,
                                java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder()))
                        .thenComparingInt(Header::id);
    }

    @FunctionalInterface
    private interface SqlWork<T> {
        T run() throws SQLException, IOException;
    }

    @FunctionalInterface
    private interface StatementBinder {
        void bind(PreparedStatement statement) throws SQLException;
    }
}
