package edu.cjlu.loong.service;

/**
 * Registration port for screens that want to be told when an order changes.
 *
 * <p>Implemented by the service that owns the writes. Kept separate from
 * {@link WaiterOperations} and {@link KitchenOperations} so a read-only screen can subscribe
 * without gaining the right to change anything.
 */
public interface OrderEvents {

    void addListener(OrderListener listener);

    void removeListener(OrderListener listener);
}
