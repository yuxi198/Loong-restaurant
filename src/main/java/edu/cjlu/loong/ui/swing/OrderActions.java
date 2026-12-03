package edu.cjlu.loong.ui.swing;

import edu.cjlu.loong.model.OrderStatus;

/**
 * Which waiter actions a screen may offer for an order in a given state.
 *
 * <p>The workflow is {@code DRAFT -> PENDING -> PREPARING -> READY -> SERVED -> PAID}. Keeping the
 * mapping here rather than inside event handlers makes it directly testable, and guarantees the
 * buttons never offer an action that the service would reject.
 */
public record OrderActions(boolean canEditLines, boolean canSubmit, boolean canServe, boolean canCheckout) {

    public static OrderActions forStatus(OrderStatus status) {
        return switch (status) {
            // Drafts are the only editable state; the kitchen has not seen them yet.
            case DRAFT -> new OrderActions(true, true, false, false);
            // In the kitchen: the waiter can only wait for it.
            case PENDING, PREPARING -> new OrderActions(false, false, false, false);
            // Ready to leave the kitchen, so the waiter can confirm delivery.
            case READY -> new OrderActions(false, false, true, false);
            // Delivered: the only remaining step is payment.
            case SERVED -> new OrderActions(false, false, false, true);
            // Paid orders are history and must never change again.
            case PAID -> new OrderActions(false, false, false, false);
        };
    }
}
