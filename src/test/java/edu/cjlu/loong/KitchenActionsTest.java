package edu.cjlu.loong;

import edu.cjlu.loong.model.OrderStatus;
import edu.cjlu.loong.ui.swing.KitchenActions;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Pins the kitchen action mapping, so a later change cannot quietly offer a move that the service
 * rejects.
 */
public class KitchenActionsTest {

    @Test
    public void pendingOrderCanStartPreparingOnly() {
        KitchenActions actions = KitchenActions.forStatus(OrderStatus.PENDING);

        assertTrue(actions.canStartPreparing());
        assertFalse(actions.canMarkReady());
    }

    @Test
    public void preparingOrderCanOnlyBeMarkedReady() {
        KitchenActions actions = KitchenActions.forStatus(OrderStatus.PREPARING);

        assertFalse("starting twice must not be offered", actions.canStartPreparing());
        assertTrue(actions.canMarkReady());
    }

    @Test
    public void statesOutsideTheKitchenOfferNothing() {
        for (OrderStatus status : new OrderStatus[]{
                OrderStatus.DRAFT, OrderStatus.READY, OrderStatus.SERVED, OrderStatus.PAID}) {
            KitchenActions actions = KitchenActions.forStatus(status);
            assertFalse(status + " is not in the kitchen", actions.canStartPreparing() || actions.canMarkReady());
        }
    }

    @Test
    public void nothingSelectedOffersNothing() {
        assertFalse(KitchenActions.NONE.canStartPreparing());
        assertFalse(KitchenActions.NONE.canMarkReady());
    }
}
