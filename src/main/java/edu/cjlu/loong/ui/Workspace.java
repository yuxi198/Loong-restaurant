package edu.cjlu.loong.ui;
import java.io.IOException;
/** Extension point for one CUI workspace. */
public interface Workspace {
    String label();
    /** Runs one action. True stays here; false returns to the main menu.
     * A cancelled/failed action must not navigate away or report an unsaved change as saved.
     */
    boolean show() throws IOException;
}
