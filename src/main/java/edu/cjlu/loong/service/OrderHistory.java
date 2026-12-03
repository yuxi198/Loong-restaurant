package edu.cjlu.loong.service;

import edu.cjlu.loong.model.Order;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Read-only reporting port for settled bills.
 *
 * <p>Kept apart from the waiter and kitchen ports so a report screen cannot change anything, and so
 * the filtering happens in the database rather than by loading every order into the screen.
 */
public interface OrderHistory {

    /**
     * Settled orders, newest submission first.
     *
     * @param tableNumber only this table, or {@code null} for every table
     * @param from        inclusive lower bound on the submission time, or {@code null}
     * @param to          exclusive upper bound on the submission time, or {@code null}
     */
    List<Order> paidOrders(Integer tableNumber, LocalDateTime from, LocalDateTime to);
}
