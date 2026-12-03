package edu.cjlu.loong;

import edu.cjlu.loong.model.MenuItem;
import edu.cjlu.loong.model.RestaurantState;
import edu.cjlu.loong.persistence.Database;
import edu.cjlu.loong.persistence.DerbyMenuDao;
import edu.cjlu.loong.persistence.PropertiesRestaurantRepository;
import edu.cjlu.loong.service.RestaurantService;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Verifies the menu data-access layer against a real embedded database rather than a stub.
 *
 * <p>Each test owns a database directory under target/ so a failure cannot leak into the next
 * test, and the real application data in data/loongdb is never touched.
 */
public class MenuDaoTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-03T10:00:00Z"), ZoneOffset.UTC);

    private final Path directory = Path.of("target", "menu-dao-" + UUID.randomUUID().toString().substring(0, 8));

    private Database database;
    private DerbyMenuDao menu;

    @Before
    public void openDatabase() throws Exception {
        database = Database.open(url());
        menu = new DerbyMenuDao(database.connection());
    }

    @After
    public void closeDatabase() {
        Database.closeCurrent();
    }

    private String url() {
        return "jdbc:derby:" + directory.toAbsolutePath().toString().replace('\\', '/') + ";create=true;user=APP";
    }

    @Test
    public void seedingFillsAnEmptyMenuAndIsNotRepeated() throws Exception {
        menu.seedIfEmpty(RestaurantState.initial().menu());
        assertEquals("the sample menu has six dishes", 6, menu.findAll().size());

        menu.seedIfEmpty(RestaurantState.initial().menu());

        assertEquals("a second launch must not duplicate the sample menu", 6, menu.findAll().size());
    }

    @Test
    public void insertedDishIsReadBackWithItsExactPrice() throws Exception {
        menu.insert(new MenuItem(1, "Mapo Tofu", "Main", new BigDecimal("24.50"), true));

        MenuItem stored = menu.findById(1).orElseThrow();

        assertEquals("Mapo Tofu", stored.name());
        assertEquals("Main", stored.category());
        assertEquals("DECIMAL(10,2) must keep the cents exactly",
                0, new BigDecimal("24.50").compareTo(stored.price()));
        assertTrue("a new dish is available by default", stored.available());
        assertFalse("an unknown ID must not be invented", menu.findById(2).isPresent());
    }

    @Test
    public void changingOnePriceDoesNotTouchTheOtherRows() throws Exception {
        menu.seedIfEmpty(RestaurantState.initial().menu());

        menu.updatePrice(2, new BigDecimal("21.50"));

        List<MenuItem> all = menu.findAll();
        assertEquals("the changed dish takes the new price",
                0, new BigDecimal("21.50").compareTo(all.get(1).price()));
        assertEquals("the neighbouring dish keeps its price",
                0, new BigDecimal("32.00").compareTo(all.get(0).price()));
    }

    @Test
    public void availabilityChangeIsPersisted() throws Exception {
        menu.insert(new MenuItem(1, "Green Tea", "Drink", new BigDecimal("6.00"), true));

        menu.updateAvailability(1, false);

        assertFalse("a sold-out dish must stay sold out after reading it again",
                menu.findById(1).orElseThrow().available());
    }

    @Test
    public void nextIdFollowsTheHighestStoredId() throws Exception {
        menu.seedIfEmpty(RestaurantState.initial().menu());
        assertEquals("the sample menu ends at ID 6", 7, menu.nextId());

        menu.insert(new MenuItem(9, "Seasonal Soup", "Side", new BigDecimal("12.00"), false));

        assertEquals("a gap in the IDs must still produce the next free one", 10, menu.nextId());
    }

    @Test
    public void dishesSurviveClosingAndReopeningTheDatabase() throws Exception {
        menu.seedIfEmpty(RestaurantState.initial().menu());
        menu.updatePrice(4, new BigDecimal("4.00"));

        database.close();
        database = Database.open(url());
        DerbyMenuDao reopened = new DerbyMenuDao(database.connection());

        assertEquals("the menu must still be complete after a restart", 6, reopened.findAll().size());
        assertEquals("the changed price must be restored",
                0, new BigDecimal("4.00").compareTo(reopened.findById(4).orElseThrow().price()));
    }

    /**
     * End-to-end check of the wiring: the service writes the menu to the database and keeps the
     * order snapshot in step, so a later order can still reference the dish that was just added.
     */
    @Test
    public void serviceSavesNewDishToTheDatabaseAndKeepsTheOrderSnapshotConsistent() throws Exception {
        menu.seedIfEmpty(RestaurantState.initial().menu());
        Path snapshot = directory.resolve("restaurant.properties");
        RestaurantService service =
                new RestaurantService(new PropertiesRestaurantRepository(snapshot), menu, CLOCK);

        service.addDish("Mapo Tofu", "Main", new BigDecimal("24.00"));

        assertEquals("the new dish is visible through the service", 7, service.menu().size());
        assertEquals("Mapo Tofu", service.menu().get(6).name());

        RestaurantService restored = new RestaurantService(
                new PropertiesRestaurantRepository(snapshot), new DerbyMenuDao(database.connection()), CLOCK);
        List<MenuItem> restoredMenu = restored.menu();
        assertEquals("the dish survives a restart", 7, restoredMenu.size());
        assertEquals("Mapo Tofu", restoredMenu.get(6).name());
        // The dish is now orderable: an order line may reference ID 7 without breaking the snapshot rules.
        int orderId = restored.createOrder(1).id();
        restored.addItem(orderId, 7, 1, "");
        assertEquals(0, new BigDecimal("24.00").compareTo(restored.order(orderId).total()));
    }
}
