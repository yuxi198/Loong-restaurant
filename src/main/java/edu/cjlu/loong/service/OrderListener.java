package edu.cjlu.loong.service;

/**
 * Notified after an order has been stored.
 *
 * <p>This is the Observer half of the kitchen board: the screen subscribes instead of polling the
 * database on a timer. The notification is delivered on the thread that performed the write, so a
 * Swing listener must marshal the update back to the event dispatch thread itself.
 */
@FunctionalInterface
public interface OrderListener {

    /** @param orderId the order that was created or changed */
    void orderChanged(int orderId);
}
