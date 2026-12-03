package edu.cjlu.loong.persistence;

import edu.cjlu.loong.model.Order;
import edu.cjlu.loong.model.OrderItem;
import edu.cjlu.loong.model.OrderStatus;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Data-access contract for orders and their lines.
 *
 * <p>An order and its lines are one aggregate: a submitted order is not valid without its lines,
 * so the read methods return fully populated {@link Order} values and never a bare header. That is
 * why line-level statements live inside this DAO instead of a separate one.
 *
 * <p>As with {@link MenuDao}, storage failures are reported as {@link IOException} and rule
 * violations stay the caller's responsibility. The connection belongs to {@code Database}; the
 * multi-statement operations below own their own transaction and restore the connection's previous
 * auto-commit setting, so the caller never sees a half-written aggregate.
 */
public interface OrderDao {

    /** One order with its lines, or an empty result when the ID does not exist. */
    Optional<Order> findById(int id) throws IOException;

    /** Every order with its lines, oldest first. */
    List<Order> findAll() throws IOException;

    /** Orders in any of the given states, oldest submission first; used for the kitchen queue. */
    List<Order> findByStatuses(Collection<OrderStatus> statuses) throws IOException;

    /**
     * Settled orders, newest submission first.
     *
     * <p>A null argument means "no restriction". {@code from} is inclusive and {@code to} is
     * exclusive, so consecutive days do not overlap.
     */
    List<Order> findPaid(Integer tableNumber, LocalDateTime from, LocalDateTime to) throws IOException;

    /** ID of the unfinished order at a table, if the table is occupied. */
    Optional<Integer> findActiveOrderIdAtTable(int tableNumber) throws IOException;

    /** Stores a new order together with its lines in one transaction. */
    void insert(Order order) throws IOException;

    /** Changes only the header, which is what a status transition needs. */
    void updateStatus(int orderId, OrderStatus status, LocalDateTime submittedAt) throws IOException;

    /** Replaces all lines of an order in one transaction; a failure leaves the previous lines intact. */
    void replaceLines(int orderId, List<OrderItem> items) throws IOException;

    /** Next order number from the database sequence. */
    int nextId() throws IOException;
}
