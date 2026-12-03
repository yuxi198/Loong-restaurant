package edu.cjlu.loong;

import edu.cjlu.loong.persistence.Database;
import edu.cjlu.loong.persistence.PropertiesRestaurantRepository;
import edu.cjlu.loong.service.RestaurantService;
import edu.cjlu.loong.ui.*;
import java.util.List;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Clock;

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
        if (args.length == 1 && args[0].equals("--help")) { System.out.println("Usage: java -jar loong-restaurant-2.0.0.jar [--data path]\nDefault data: data/restaurant.properties (relative to current directory)\nThe embedded Derby database is created in data/loongdb on first launch."); return; }
        if (!(args.length == 0 || (args.length == 2 && args[0].equals("--data")))) { System.err.println("Invalid arguments. Use --help."); System.exit(2); }
        try {
            // Creates data/loongdb and the schema on first launch; the shutdown hook closes it.
            Database.getInstance();
            Path path = Path.of(args.length == 0 ? "data/restaurant.properties" : args[1]);
            var service = new RestaurantService(new PropertiesRestaurantRepository(path), Clock.systemDefaultZone());
            createUi(service, new InputStreamReader(System.in, StandardCharsets.UTF_8), new OutputStreamWriter(System.out, StandardCharsets.UTF_8)).run();
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("Startup failed: " + e.getMessage() + "\nExisting data has not been reset. Check or restore the file, or use --data with a new path."); System.exit(1);
        } catch (SQLException e) {
            System.err.println("Database startup failed: " + e.getMessage() + "\nExisting data has not been reset."); System.exit(1);
        }
    }
}
