package edu.cjlu.loong;

import edu.cjlu.loong.model.RestaurantState;
import edu.cjlu.loong.persistence.Database;
import edu.cjlu.loong.persistence.DerbyMenuDao;
import edu.cjlu.loong.persistence.PropertiesRestaurantRepository;
import edu.cjlu.loong.service.RestaurantService;
import edu.cjlu.loong.ui.*;
import edu.cjlu.loong.ui.swing.MenuAdminFrame;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Clock;
import java.util.List;

public final class App {

    /** Orders still live in this snapshot file; the menu lives in the embedded database. */
    private static final Path DEFAULT_DATA = Path.of("data/restaurant.properties");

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
            System.out.println("Usage: java -jar loong-restaurant-2.0.0.jar [--gui] [--data path]"
                + "\n  --gui        start the Swing user interface"
                + "\n  --data path  orders file, default " + DEFAULT_DATA
                + "\nThe menu and the schema are created in data/loongdb on first launch.");
            return;
        }
        if (args.length == 1 && args[0].equals("--gui")) {
            launchGui();
            return;
        }
        if (!(args.length == 0 || (args.length == 2 && args[0].equals("--data")))) {
            System.err.println("Invalid arguments. Use --help.");
            System.exit(2);
        }
        try {
            Path data = args.length == 0 ? DEFAULT_DATA : Path.of(args[1]);
            createUi(build(data), new InputStreamReader(System.in, StandardCharsets.UTF_8),
                new OutputStreamWriter(System.out, StandardCharsets.UTF_8)).run();
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("Startup failed: " + e.getMessage() + "\nExisting data has not been reset. Check or restore the file, or use --data with a new path.");
            System.exit(1);
        } catch (SQLException e) {
            System.err.println("Database startup failed: " + e.getMessage() + "\nExisting data has not been reset.");
            System.exit(1);
        }
    }

    /** Creates the database on first launch and wires the menu DAO into the service. */
    private static RestaurantService build(Path dataFile) throws IOException, SQLException {
        Database database = Database.getInstance();
        DerbyMenuDao menuDao = new DerbyMenuDao(database.connection());
        menuDao.seedIfEmpty(RestaurantState.initial().menu());
        return new RestaurantService(new PropertiesRestaurantRepository(dataFile), menuDao, Clock.systemDefaultZone());
    }

    private static void launchGui() {
        try {
            UIManager.setLookAndFeel("javax.swing.plaf.nimbus.NimbusLookAndFeel");
        } catch (Exception ignored) {
            // The platform look and feel is a cosmetic choice; the window still works without it.
        }
        try {
            RestaurantService service = build(DEFAULT_DATA);
            SwingUtilities.invokeLater(() -> new MenuAdminFrame(service).setVisible(true));
        } catch (IOException | SQLException e) {
            System.err.println("GUI startup failed: " + e.getMessage());
            System.exit(1);
        }
    }
}
