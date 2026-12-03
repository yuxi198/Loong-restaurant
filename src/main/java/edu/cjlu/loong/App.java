package edu.cjlu.loong;

import edu.cjlu.loong.model.SampleMenu;
import edu.cjlu.loong.persistence.Database;
import edu.cjlu.loong.persistence.DerbyMenuDao;
import edu.cjlu.loong.persistence.DerbyOrderDao;
import edu.cjlu.loong.service.RestaurantService;
import edu.cjlu.loong.ui.*;
import edu.cjlu.loong.ui.swing.MainFrame;
import edu.cjlu.loong.ui.swing.UiLanguage;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.Clock;
import java.util.List;

public final class App {

    private App() { }

    /** Composition root: concrete choices stay outside the UI navigation and workspace classes. */
    public static ConsoleUi createUi(RestaurantService service, Reader input, Writer output) {
        ConsoleSession session = new ConsoleSession(input, output);
        return new ConsoleUi(List.of(new MenuWorkspace(service.administration(), session),
            new WaiterWorkspace(service.waiter(), service.administration(), session),
            new KitchenWorkspace(service.kitchen(), session)), service.waiter(), session);
    }

    public static void main(String[] args) {
        if (args.length == 1 && args[0].equals("--help")) {
            System.out.println("Usage: java -jar loong-restaurant-2.0.0.jar [--gui]"
                + "\n  --gui  start the Swing user interface"
                + "\nEverything is stored in data/loongdb, which is created on first launch.");
            return;
        }
        if (args.length == 1 && args[0].equals("--gui")) {
            launchGui();
            return;
        }
        if (args.length != 0) {
            System.err.println("Invalid arguments. Use --help.");
            System.exit(2);
        }
        try {
            createUi(build(), new InputStreamReader(System.in, StandardCharsets.UTF_8),
                new OutputStreamWriter(System.out, StandardCharsets.UTF_8)).run();
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("Startup failed: " + e.getMessage() + "\nExisting data has not been reset.");
            System.exit(1);
        } catch (SQLException e) {
            System.err.println("Database startup failed: " + e.getMessage() + "\nExisting data has not been reset.");
            System.exit(1);
        }
    }

    /** Creates the database on first launch, seeds an empty menu and wires both DAOs. */
    private static RestaurantService build() throws IOException, SQLException {
        Database database = Database.getInstance();
        DerbyMenuDao menuDao = new DerbyMenuDao(database.connection());
        menuDao.seedIfEmpty(SampleMenu.dishes());
        DerbyOrderDao orderDao = new DerbyOrderDao(database.connection());
        return new RestaurantService(menuDao, orderDao, Clock.systemDefaultZone());
    }

    private static void launchGui() {
        // Dialog buttons follow the JVM locale; force English so they match the interface text.
        UiLanguage.useEnglish();
        try {
            UIManager.setLookAndFeel("javax.swing.plaf.nimbus.NimbusLookAndFeel");
        } catch (Exception ignored) {
            // The platform look and feel is a cosmetic choice; the window still works without it.
        }
        MainFrame.installErrorHandler();
        try {
            RestaurantService service = build();
            SwingUtilities.invokeLater(() -> new MainFrame(service).setVisible(true));
        } catch (IOException | SQLException e) {
            System.err.println("GUI startup failed: " + e.getMessage());
            System.exit(1);
        }
    }
}
