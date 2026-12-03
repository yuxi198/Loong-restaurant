package edu.cjlu.loong.ui.swing;

import edu.cjlu.loong.model.OrderStatus;

/**
 * Which kitchen actions a board may offer for an order in a given state.
 *
 * <p>The counterpart of {@link OrderActions} for the kitchen side: the mapping lives here instead of
 * inside the button handlers, so it is testable and the board can never offer a move the service
 * would reject. Only {@code PENDING} and {@code PREPARING} orders ever reach the board.
 */
public record KitchenActions(boolean canStartPreparing, boolean canMarkReady) {

    /** Nothing selected, or an order that is not in the kitchen. */
    public static final KitchenActions NONE = new KitchenActions(false, false);

    public static KitchenActions forStatus(OrderStatus status) {
        return switch (status) {
            // Waiting for a cook to pick it up.
            case PENDING -> new KitchenActions(true, false);
            // Being cooked: the only remaining kitchen move is to finish it.
            case PREPARING -> new KitchenActions(false, true);
            // Drafts are not sent to the kitchen, and everything from READY onwards has left it.
            case DRAFT, READY, SERVED, PAID -> NONE;
        };
    }
}
