package edu.cjlu.loong;

import edu.cjlu.loong.model.OrderStatus;
import edu.cjlu.loong.ui.swing.OrderActions;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Checks the mapping between an order status and the actions the waiter screen may offer.
 *
 * <p>This is a rule test, not a widget test: it runs without a display and pins down that the
 * buttons never invite an action the service would reject (editing a submitted order, paying twice).
 */
public class OrderActionsTest {

    @Test
    public void draftAllowsEditingAndSubmitting() {
        OrderActions actions = OrderActions.forStatus(OrderStatus.DRAFT);
        assertTrue("a draft must be editable", actions.canEditLines());
        assertTrue("a draft with lines can be submitted", actions.canSubmit());
        assertFalse("a draft cannot be served", actions.canServe());
        assertFalse("a draft cannot be paid", actions.canCheckout());
    }

    @Test
    public void kitchenStatesAllowNoWaiterAction() {
        for (OrderStatus status : new OrderStatus[]{OrderStatus.PENDING, OrderStatus.PREPARING}) {
            OrderActions actions = OrderActions.forStatus(status);
            assertFalse(status + " must not be editable", actions.canEditLines());
            assertFalse(status + " must not be submitted again", actions.canSubmit());
            assertFalse(status + " is not served yet", actions.canServe());
            assertFalse(status + " is not payable yet", actions.canCheckout());
        }
    }

    @Test
    public void readyOrderCanOnlyBeServed() {
        OrderActions actions = OrderActions.forStatus(OrderStatus.READY);
        assertTrue("a ready order can be handed to the guest", actions.canServe());
        assertFalse("a ready order is no longer editable", actions.canEditLines());
    }

    @Test
    public void servedOrderCanOnlyBePaid() {
        OrderActions actions = OrderActions.forStatus(OrderStatus.SERVED);
        assertTrue("a served order is waiting for payment", actions.canCheckout());
        assertFalse("a served order is no longer editable", actions.canEditLines());
        assertFalse("a served order cannot be served twice", actions.canServe());
    }

    @Test
    public void paidOrderIsFrozen() {
        OrderActions actions = OrderActions.forStatus(OrderStatus.PAID);
        assertFalse("a paid order must never change", actions.canEditLines());
        assertFalse("a paid order cannot be submitted again", actions.canSubmit());
        assertFalse("a paid order cannot be served again", actions.canServe());
        assertFalse("a paid order cannot be paid twice", actions.canCheckout());
    }
}
