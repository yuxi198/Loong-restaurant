package edu.cjlu.loong.ui.swing;

import edu.cjlu.loong.persistence.Database;
import edu.cjlu.loong.service.RestaurantService;

import javax.swing.*;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Toolkit;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Main window: one card per workspace, switched from a toolbar so the staff can move between the
 * menu, the waiter workspace and (from the next round) the kitchen and the order history without
 * losing their place.
 *
 * <p>Closing the window shuts the embedded database down explicitly; Derby keeps a lock file open
 * until the engine stops.
 */
public final class MainFrame extends JFrame {

    private static final String MENU = "Menu";
    private static final String ORDERING = "Ordering";
    private static final String KITCHEN = "Kitchen";
    private static final String HISTORY = "History";

    private final CardLayout cards = new CardLayout();
    private final JPanel cardsPanel = new JPanel(cards);
    private final Map<String, JToggleButton> navigation = new LinkedHashMap<>();

    public MainFrame(RestaurantService service) {
        super("Loong Restaurant");
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);

        cardsPanel.add(new MenuPanel(service), MENU);
        cardsPanel.add(new OrderPanel(service), ORDERING);
        cardsPanel.add(new KitchenPanel(service), KITCHEN);
        cardsPanel.add(new HistoryPanel(service), HISTORY);

        add(toolbar(), BorderLayout.NORTH);
        add(cardsPanel, BorderLayout.CENTER);

        showCard(MENU);
        pack();
        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        setSize(Math.min(Math.max(getWidth(), 1180), Math.max(640, screen.width - 80)),
                Math.min(Math.max(getHeight(), 700), Math.max(480, screen.height - 80)));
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

    /**
     * Routes any uncaught exception, including one thrown on the event dispatch thread, to the same
     * dialog the screens use. Without it such a failure would only reach the console.
     */
    public static void installErrorHandler() {
        Thread.setDefaultUncaughtExceptionHandler((thread, failure) -> SwingTasks.showError(null, failure));
    }

    private JComponent toolbar() {
        JToolBar bar = new JToolBar();
        bar.setFloatable(false);
        bar.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));

        JLabel brand = new JLabel("Loong Restaurant");
        brand.setFont(brand.getFont().deriveFont(Font.BOLD, 16f));
        bar.add(brand);
        bar.addSeparator(new Dimension(24, 0));

        ButtonGroup group = new ButtonGroup();
        for (String name : new String[]{MENU, ORDERING, KITCHEN, HISTORY}) {
            JToggleButton button = new JToggleButton(name);
            button.addActionListener(event -> showCard(name));
            group.add(button);
            bar.add(button);
            navigation.put(name, button);
        }
        return bar;
    }

    private void showCard(String name) {
        cards.show(cardsPanel, name);
        JToggleButton button = navigation.get(name);
        if (button != null) {
            button.setSelected(true);
        }
    }
}
