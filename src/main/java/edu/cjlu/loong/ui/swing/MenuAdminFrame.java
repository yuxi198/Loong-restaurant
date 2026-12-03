package edu.cjlu.loong.ui.swing;

import edu.cjlu.loong.persistence.Database;
import edu.cjlu.loong.service.RestaurantService;

import javax.swing.*;
import java.awt.Dimension;
import java.awt.Toolkit;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/**
 * Temporary window that hosts the menu screen.
 *
 * <p>It exists only for this round: the navigation skeleton with one card per workspace arrives
 * next, and then this class is replaced by the main frame.
 *
 * <p>Closing the window shuts the database down explicitly, because an embedded Derby database
 * keeps a lock file open until the engine stops.
 */
public final class MenuAdminFrame extends JFrame {

    public MenuAdminFrame(RestaurantService service) {
        super("Loong Restaurant - Menu administration");
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        setContentPane(new MenuPanel(service));
        // Start from the content size, then grow to a comfortable floor, capped by the screen so
        // the window still fits on a small or scaled display.
        pack();
        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        setSize(Math.min(Math.max(getWidth(), 1180), Math.max(640, screen.width - 80)),
                Math.min(Math.max(getHeight(), 640), Math.max(480, screen.height - 80)));
        setLocationRelativeTo(null);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                Database.closeCurrent();
                dispose();
                System.exit(0);
            }
        });
    }
}
