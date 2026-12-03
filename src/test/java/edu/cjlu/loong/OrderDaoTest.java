package edu.cjlu.loong;

import edu.cjlu.loong.model.MenuItem;
import edu.cjlu.loong.model.Order;
import edu.cjlu.loong.model.OrderItem;
import edu.cjlu.loong.model.OrderStatus;
import edu.cjlu.loong.persistence.Database;
import edu.cjlu.loong.persistence.DerbyMenuDao;
import edu.cjlu.loong.persistence.DerbyOrderDao;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

/**
 * Integration tests for {@link DerbyOrderDao} against a real embedded database.
 *
 * <p>One database is opened for the whole class and the tables are cleared before each test, so
 * every case starts from a known state without paying for an engine start each time.
 */
public class OrderDaoTest {

    private static final Path DATABASE_DIRECTORY =
            Path.of("target", "order-dao-test-" + UUID.randomUUID().toString().substring(0, 8));

    private static Database database;
    private static DerbyOrderDao orders;
    private static DerbyMenuDao menu;

    private static final LocalDateTime NOON = LocalDateTime.of(2026, 12, 3, 12, 0);

    @BeforeClass
    public static void openDatabase() throws Exception {
        database = Database.open("jdbc:derby:"
                + DATABASE_DIRECTORY.toAbsolutePath().toString().replace('\\', '/')
                + ";create=true;user=APP");
        orders = new DerbyOrderDao(database.connection());
        menu = new DerbyMenuDao(database.connection());
    }

    @AfterClass
    public static void closeDatabase() {
        Database.closeCurrent();
    }

    @Before
    public void resetTables() throws Exception {
        try (Statement statement = database.connection().createStatement()) {
            statement.executeUpdate("DELETE FROM ORDER_LINE");
            statement.executeUpdate("DELETE FROM ORDERS");
            statement.executeUpdate("DELETE FROM MENU_ITEM");
        }
        menu.insert(new MenuItem(1, "Kung Pao Chicken", "Main", new BigDecimal("32.00"), true));
        menu.insert(new MenuItem(2, "Steamed Rice", "Side", new BigDecimal("3.00"), true));
    }

    @Test
    public void insertedOrderComesBackWithItsLines() throws Exception {
        Order draft = draftWithLines(3, 1,
                line(1, "Kung Pao Chicken", "32.00", 2),
                line(2, "Steamed Rice", "3.00", 1));

        orders.insert(draft);

        Order stored = orders.findById(3).orElseThrow();
        assertEquals(3, stored.id());
        assertEquals(1, stored.tableNumber());
        assertEquals(OrderStatus.DRAFT, stored.status());
        assertEquals(2, stored.items().size());
        assertEquals("Kung Pao Chicken", stored.items().get(0).dishName());
        assertEquals(0, new BigDecimal("67.00").compareTo(stored.total()));
    }

    @Test
    public void statusChangeOnlyTouchesTheHeader() throws Exception {
        orders.insert(draftWithLines(4, 1, line(1, "Kung Pao Chicken", "32.00", 1)));

        orders.updateStatus(4, OrderStatus.PENDING, NOON);

        Order stored = orders.findById(4).orElseThrow();
        assertEquals(OrderStatus.PENDING, stored.status());
        assertEquals(NOON, stored.submittedAt());
        assertEquals("a status change must not disturb the lines", 1, stored.items().size());
    }

    @Test
    public void replacingLinesKeepsTheOrderAndSwapsTheItems() throws Exception {
        orders.insert(draftWithLines(5, 1,
                line(1, "Kung Pao Chicken", "32.00", 1),
                line(2, "Steamed Rice", "3.00", 1)));

        orders.replaceLines(5, List.of(line(2, "Steamed Rice", "3.00", 4)));

        Order stored = orders.findById(5).orElseThrow();
        assertEquals(1, stored.items().size());
        assertEquals(4, stored.items().get(0).quantity());
        assertEquals(0, new BigDecimal("12.00").compareTo(stored.total()));
    }

    @Test
    public void failedLineWriteRollsBackAndKeepsThePreviousItems() throws Exception {
        orders.insert(draftWithLines(6, 1,
                line(1, "Kung Pao Chicken", "32.00", 2),
                line(2, "Steamed Rice", "3.00", 1)));

        // Dish 999 does not exist, so the foreign key rejects the second statement of the
        // transaction. The delete that already ran must be rolled back with it.
        List<OrderItem> broken = List.of(
                line(1, "Kung Pao Chicken", "32.00", 1),
                new OrderItem(999, "Ghost Dish", new BigDecimal("1.00"), 1, null));

        assertThrows(IOException.class, () -> orders.replaceLines(6, broken));

        Order stored = orders.findById(6).orElseThrow();
        assertEquals("a failed replacement must leave the previous lines untouched", 2, stored.items().size());
        assertEquals(2, stored.items().get(0).quantity());
    }

    @Test
    public void occupiedTableIsFoundWhileAPaidOrderReleasesIt() throws Exception {
        orders.insert(draftWithLines(7, 9, line(1, "Kung Pao Chicken", "32.00", 1)));

        assertEquals(7, orders.findActiveOrderIdAtTable(9).orElseThrow().intValue());

        orders.updateStatus(7, OrderStatus.PAID, NOON);

        assertTrue("a paid order must release its table", orders.findActiveOrderIdAtTable(9).isEmpty());
    }

    @Test
    public void kitchenQueueIsOrderedBySubmissionTime() throws Exception {
        orders.insert(draftWithLines(8, 1, line(1, "Kung Pao Chicken", "32.00", 1)));
        orders.insert(draftWithLines(9, 2, line(1, "Steamed Rice", "3.00", 2)));
        orders.insert(draftWithLines(10, 3, line(1, "Kung Pao Chicken", "32.00", 1)));
        orders.updateStatus(9, OrderStatus.PENDING, NOON.minusMinutes(5));
        orders.updateStatus(8, OrderStatus.PENDING, NOON);

        List<Order> queue = orders.findByStatuses(List.of(OrderStatus.PENDING, OrderStatus.PREPARING));

        assertEquals(List.of(9, 8), queue.stream().map(Order::id).toList());
        assertFalse("drafts are not part of the kitchen queue",
                queue.stream().anyMatch(order -> order.id() == 10));
    }

    @Test
    public void nextIdComesFromTheDatabaseSequence() throws Exception {
        int first = orders.nextId();
        int second = orders.nextId();

        assertTrue("the sequence must hand out increasing values", second == first + 1);
    }

    @Test
    public void unknownOrderComesBackAsEmptyInsteadOfBeingInvented() throws Exception {
        assertTrue("an unknown order must not be fabricated", orders.findById(404).isEmpty());
        assertTrue("an empty kitchen queue must be an empty list", orders.findByStatuses(
                List.of(OrderStatus.PENDING, OrderStatus.PREPARING)).isEmpty());
    }

    @Test
    public void paidOrdersCanBeFilteredByTableAndSubmissionWindow() throws Exception {
        orders.insert(draftWithLines(20, 1, line(1, "Kung Pao Chicken", "32.00", 1)));
        orders.insert(draftWithLines(21, 2, line(1, "Kung Pao Chicken", "32.00", 2)));
        orders.insert(draftWithLines(22, 1, line(2, "Steamed Rice", "3.00", 5)));
        orders.updateStatus(20, OrderStatus.PAID, NOON);
        orders.updateStatus(21, OrderStatus.PAID, NOON.plusDays(1));
        orders.updateStatus(22, OrderStatus.PENDING, NOON);

        assertEquals("unpaid orders never enter the history",
                List.of(21, 20), ids(orders.findPaid(null, null, null)));
        assertEquals("filtering by table keeps only that table",
                List.of(20), ids(orders.findPaid(1, null, null)));
        assertEquals("the lower bound is inclusive",
                List.of(21), ids(orders.findPaid(null, NOON.plusDays(1), null)));
        assertEquals("the upper bound is exclusive, so a day does not overlap the next",
                List.of(20), ids(orders.findPaid(null, NOON, NOON.plusDays(1))));
        assertTrue("a window with no paid order is empty",
                orders.findPaid(2, NOON.plusDays(2), null).isEmpty());
    }

    @Test
    public void aDishUsedByAnOrderCannotBeDeleted() throws Exception {
        orders.insert(draftWithLines(30, 1, line(1, "Kung Pao Chicken", "32.00", 1)));

        IOException failure = assertThrows(IOException.class, () -> menu.delete(1));

        assertTrue("the message must tell the user what to do instead",
                failure.getMessage().contains("sold out"));
        assertTrue("the dish must survive so the bill stays readable", menu.findById(1).isPresent());
        assertEquals("the bill still quotes its dish name", "Kung Pao Chicken",
                orders.findById(30).orElseThrow().items().get(0).dishName());
    }

    // ------------------------------------------------------------- helpers

    /** A draft is always created before it is submitted, otherwise the domain rejects the order. */
    private static Order draftWithLines(int id, int table, OrderItem... items) {
        return new Order(id, table, OrderStatus.DRAFT, NOON.minusHours(1), null, List.of(items));
    }

    private static OrderItem line(int dishId, String name, String price, int quantity) {
        return new OrderItem(dishId, name, new BigDecimal(price), quantity, null);
    }

    private static List<Integer> ids(List<Order> orders) {
        return orders.stream().map(Order::id).toList();
    }
}
