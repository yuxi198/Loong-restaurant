package edu.cjlu.loong;

import edu.cjlu.loong.fake.InMemoryMenuDao;
import edu.cjlu.loong.fake.InMemoryOrderDao;
import edu.cjlu.loong.model.*;
import edu.cjlu.loong.persistence.OrderDao;
import edu.cjlu.loong.service.RestaurantService;
import edu.cjlu.loong.ui.ConsoleUi;
import java.io.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.*;
import static org.junit.Assert.*;

/**
 * Business rules and console behaviour.
 *
 * <p>The services run on in-memory DAOs: these tests are about rules, not SQL. Statement-level
 * behaviour is covered by {@code MenuDaoTest}, {@code OrderDaoTest} and {@code DatabaseTest}.
 */
public class RestaurantTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-10-20T10:00:00Z"), ZoneOffset.UTC);
    private RestaurantService service;
    private InMemoryMenuDao menuDao;
    private InMemoryOrderDao orderDao;
    @Before public void setup() throws Exception { reset(); }

    /** Fresh stores seeded with the sample menu, as the composition root would do on first launch. */
    private void reset() {
        menuDao = new InMemoryMenuDao(SampleMenu.dishes());
        orderDao = new InMemoryOrderDao();
        service = new RestaurantService(menuDao, orderDao, CLOCK);
    }

    /** A second service over the same stores, as if the application had been restarted. */
    private RestaurantService restarted() { return new RestaurantService(menuDao, orderDao, CLOCK); }

    private int populatedOrder(int table) throws IOException { int id = service.createOrder(table).id(); service.addItem(id, 1, 2, "Less spicy"); return id; }
    private void served(int id) throws IOException { service.submit(id); service.startPreparing(id); service.markReady(id); service.confirmServing(id); }
    @Test public void firstRunSeedsTheMenuAndStartsEmpty() { assertEquals(6, service.menu().size()); assertTrue(service.orders().isEmpty()); }
    @Test public void completesLifecycleAndReleasesTable() throws Exception { int id = populatedOrder(1); served(id); service.checkout(id, true); assertEquals(OrderStatus.PAID, service.order(id).status()); assertEquals(new BigDecimal("64.00"), service.order(id).total()); assertEquals(2, service.createOrder(1).id()); }
    @Test public void activeTableCannotBeReused() throws Exception { service.createOrder(2); assertThrows(IllegalArgumentException.class, () -> service.createOrder(2)); assertEquals(1, service.orders().size()); }
    @Test public void tableBoundsAreEnforced() { assertThrows(IllegalArgumentException.class, () -> service.createOrder(0)); assertThrows(IllegalArgumentException.class, () -> service.createOrder(21)); }
    @Test public void emptyDraftCannotBeSubmitted() throws Exception { int id = service.createOrder(1).id(); assertThrows(IllegalArgumentException.class, () -> service.submit(id)); assertEquals(OrderStatus.DRAFT, service.order(id).status()); }
    @Test public void unavailableDishAndInvalidQuantityAreRejected() throws Exception { int id = service.createOrder(1).id(); assertThrows(IllegalArgumentException.class, () -> service.addItem(id, 6, 1, "")); assertThrows(IllegalArgumentException.class, () -> service.addItem(id, 1, 0, "")); assertThrows(IllegalArgumentException.class, () -> service.addItem(id, 1, 100, "")); assertTrue(service.order(id).items().isEmpty()); }
    @Test public void editRemoveAndNoteRoundTrip() throws Exception { int id = populatedOrder(1); service.editItem(id, 1, 3, "不要辣 = mild : yes \\ ok"); assertEquals(3, restarted().order(id).items().get(0).quantity()); assertEquals("不要辣 = mild : yes \\ ok", restarted().order(id).items().get(0).note()); service.removeItem(id, 1); assertTrue(service.order(id).items().isEmpty()); }
    @Test public void submittedOrderCannotBeEdited() throws Exception { int id = populatedOrder(1); service.submit(id); assertThrows(IllegalArgumentException.class, () -> service.editItem(id, 1, 2, "Changed")); assertThrows(IllegalArgumentException.class, () -> service.removeItem(id, 1)); assertThrows(IllegalArgumentException.class, () -> service.addItem(id, 2, 1, "")); }
    @Test public void transitionCannotSkipOrGoBackwards() throws Exception { int id = populatedOrder(1); assertThrows(IllegalArgumentException.class, () -> service.markReady(id)); assertThrows(IllegalArgumentException.class, () -> service.checkout(id, true)); service.submit(id); assertThrows(IllegalArgumentException.class, () -> service.submit(id)); }
    @Test public void unconfirmedOrRepeatedPaymentDoesNotChangeState() throws Exception { int id = populatedOrder(1); served(id); assertThrows(IllegalArgumentException.class, () -> service.checkout(id, false)); assertEquals(OrderStatus.SERVED, service.order(id).status()); service.checkout(id, true); assertThrows(IllegalArgumentException.class, () -> service.checkout(id, true)); }
    @Test public void kitchenQueueHasOnlyPendingAndPreparingInStableOrder() throws Exception { int first = populatedOrder(1), second = populatedOrder(2); service.submit(second); service.submit(first); assertEquals(List.of(first, second), service.kitchenQueue().stream().map(Order::id).toList()); service.startPreparing(first); service.markReady(first); assertEquals(List.of(second), service.kitchenQueue().stream().map(Order::id).toList()); }
    @Test public void menuUpdatesDoNotRepriceExistingLines() throws Exception { int id = populatedOrder(1); service.changePrice(1, new BigDecimal("40.00")); service.addItem(id, 1, 1, "new line"); assertEquals(new BigDecimal("104.00"), service.order(id).total()); assertEquals(new BigDecimal("32.00"), service.order(id).items().get(0).unitPrice()); }
    @Test public void moneyUsesExactDecimalArithmetic() throws Exception { service.addDish("Test A", "Test", new BigDecimal("0.10")); service.addDish("Test B", "Test", new BigDecimal("0.20")); int id = service.createOrder(1).id(); service.addItem(id, 7, 1, ""); service.addItem(id, 8, 1, ""); assertEquals(new BigDecimal("0.30"), service.order(id).total()); assertThrows(IllegalArgumentException.class, () -> service.changePrice(7, new BigDecimal("0.001"))); }
    @Test public void stateIsReadBackThroughAFreshService() throws Exception { int id = populatedOrder(1); service.submit(id); service.setAvailability(2, false); RestaurantService restored = restarted(); assertEquals(service.menu(), restored.menu()); assertEquals(service.orders(), restored.orders()); assertEquals(2, restored.createOrder(2).id()); }
    @Test public void saveFailureDoesNotCommitMemory() throws Exception {
        OrderDao failure = new InMemoryOrderDao() {
            @Override public void insert(Order order) throws IOException { throw new IOException("simulated disk failure"); }
        };
        RestaurantService isolated = new RestaurantService(new InMemoryMenuDao(SampleMenu.dishes()), failure, CLOCK);
        assertThrows(IOException.class, () -> isolated.createOrder(1)); assertTrue(isolated.orders().isEmpty());
    }
    @Test public void deletingADishRemovesItFromTheMenu() throws Exception {
        service.deleteDish(6);
        assertEquals(5, service.menu().size());
        assertFalse(service.menu().stream().anyMatch(dish -> dish.id() == 6));
        assertThrows(IllegalArgumentException.class, () -> service.deleteDish(999));
    }
    @Test public void returnedCollectionsCannotBeMutated() throws Exception { int id = populatedOrder(1); assertThrows(UnsupportedOperationException.class, () -> service.menu().clear()); assertThrows(UnsupportedOperationException.class, () -> service.order(id).items().clear()); }
    @Test public void consoleHandlesMalformedInputBackAndEndOfInput() {
        StringWriter out = new StringWriter(); App.createUi(service, new StringReader("2\n1\nabc\nb\n"), out).run();
        assertTrue(out.toString().contains("Enter a whole number")); assertTrue(out.toString().contains("Input cancelled")); assertTrue(out.toString().contains("Goodbye")); assertTrue(service.orders().isEmpty());
    }
    @Test public void consoleCompletesRealUserJourney() {
        String commands = "2\n1\n1\n2\n1\n1\n2\nLess spicy\n5\n1\n0\n3\n1\n1\n2\n1\n0\n2\n6\n1\n7\n1\ny\n0\n0\n";
        StringWriter out = new StringWriter(); App.createUi(service, new StringReader(commands), out).run();
        assertEquals(OrderStatus.PAID, service.order(1).status()); assertTrue(out.toString().contains("Total CNY 64.00")); assertFalse(out.toString().contains("Cannot complete"));
    }
    private String console(String commands) {
        StringWriter output = new StringWriter();
        App.createUi(service, new StringReader(commands), output).run(); return output.toString();
    }
    private int occurrences(String text, String part) { return text.split(java.util.regex.Pattern.quote(part), -1).length - 1; }
    @Test public void workspacePersistsAfterSuccessErrorAndCancelledInput() {
        String output = console("2\n1\n1\n8\n999\n2\nb\n8\n1\nq\n");
        assertEquals(1, occurrences(output, "=== MAIN MENU ==="));
        assertEquals(5, occurrences(output, "=== WAITER WORKSPACE ==="));
        assertTrue(output.contains("Order not found: 999")); assertTrue(output.contains("Input cancelled."));
        assertEquals(1, service.orders().size()); assertTrue(output.contains("Order #1 | Table 1 | DRAFT"));
    }
    @Test public void occupiedAndInvalidTablesRetryAtTableSelection() throws Exception {
        service.createOrder(1);
        String output = console("2\n1\n1\n21\nabc\n2\nq\n");
        assertEquals(2, service.orders().size()); assertEquals(2, service.order(2).tableNumber());
        assertTrue(output.contains("Free tables: [2, 3, 4"));
        assertTrue(output.contains("already has an unfinished order"));
        assertEquals(2, occurrences(output, "=== WAITER WORKSPACE ==="));
        assertEquals(4, occurrences(output, "Choose table 1-20"));
    }
    @Test public void fullRestaurantDoesNotAskForAnImpossibleTable() throws Exception {
        for (int table = 1; table <= 20; table++) service.createOrder(table);
        String output = console("2\n1\nq\n");
        assertTrue(output.contains("No free tables")); assertFalse(output.contains("Choose table 1-20"));
        assertEquals(20, service.orders().size()); assertEquals(1, occurrences(output, "=== MAIN MENU ==="));
    }
    @Test public void kitchenShowsEligibleIdsAndRetriesIneligibleOrders() throws Exception {
        int pending = populatedOrder(1), preparing = populatedOrder(2);
        service.submit(pending); service.submit(preparing); service.startPreparing(preparing);
        String output = console("3\n1\n" + preparing + "\n999\n" + pending + "\n2\n" + pending + "\nq\n");
        assertTrue(output.contains("Selectable order IDs: [1]")); assertTrue(output.contains("Selectable order IDs: [1, 2]"));
        assertTrue(output.contains("Choose one of the listed order IDs"));
        assertEquals(OrderStatus.READY, service.order(pending).status());
        assertEquals(OrderStatus.PREPARING, service.order(preparing).status());
        assertEquals(1, occurrences(output, "=== MAIN MENU ==="));
    }
    @Test public void kitchenWithNoEligibleOrdersStaysInWorkspace() {
        String output = console("3\n1\n2\nq\n");
        assertTrue(output.contains("No PENDING orders available")); assertTrue(output.contains("No PREPARING orders available"));
        assertFalse(output.contains("Choose order ID")); assertEquals(3, occurrences(output, "=== KITCHEN WORKSPACE ==="));
    }
    @Test public void addingDishSelectsCategoryByNumberAndPreservesInputDuringRetry() throws Exception {
        String output = console("1\n1\nLemon Tea\nDrink\n99\n3\n10.00\nq\n");
        MenuItem added = service.menu().get(6);
        assertEquals("Lemon Tea", added.name()); assertEquals("Drink", added.category());
        assertEquals(new BigDecimal("10.00"), added.price()); assertTrue(output.contains("1 Main\n2 Side\n3 Drink".replace("\n", System.lineSeparator())));
        assertEquals(1, occurrences(output, "Dish name >")); assertEquals(1, occurrences(output, "=== MAIN MENU ==="));
        assertEquals(service.menu(), restarted().menu());
    }
    @Test public void backAtWorkspaceMenuReturnsHomeAndCategoryCancelAddsNothing() {
        String output = console("1\n1\nCancelled dish\nb\nb\n2\n0\n3\nb\n0\n");
        assertEquals(6, service.menu().size()); assertEquals(4, occurrences(output, "=== MAIN MENU ==="));
        assertTrue(output.contains("=== MENU AND ADMINISTRATION WORKSPACE ==="));
        assertTrue(output.contains("=== WAITER WORKSPACE ===")); assertTrue(output.contains("=== KITCHEN WORKSPACE ==="));
    }
    @Test public void dishPriceMustBePositiveWithAtMostTwoDecimals() {
        assertThrows("a zero price is not a menu item", IllegalArgumentException.class,
                () -> service.addDish("Free Water", "Drink", BigDecimal.ZERO));
        assertThrows("a negative price is not a menu item", IllegalArgumentException.class,
                () -> service.addDish("Refund", "Drink", new BigDecimal("-1.00")));
        assertThrows("three decimals cannot be stored in DECIMAL(10,2)", IllegalArgumentException.class,
                () -> service.addDish("Precise", "Drink", new BigDecimal("1.005")));
        assertEquals("a rejected dish must not reach the menu", 6, service.menu().size());
    }
    @Test public void quantityEdgesAreAcceptedAtOneAndNinetyNine() throws Exception {
        int id = service.createOrder(1).id();
        service.addItem(id, 1, 1, "");
        service.addItem(id, 4, 99, "");
        assertEquals("1 and 99 are the inclusive bounds", new BigDecimal("329.00"), service.order(id).total());
        assertThrows(IllegalArgumentException.class, () -> service.addItem(id, 1, 0, ""));
        assertThrows(IllegalArgumentException.class, () -> service.addItem(id, 1, 100, ""));
        assertEquals("a rejected line must not be added", 2, service.order(id).items().size());
    }
    @Test public void unknownIdsAreRejectedWithoutSideEffects() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> service.order(999));
        assertThrows(IllegalArgumentException.class, () -> service.addItem(999, 1, 1, ""));
        assertThrows(IllegalArgumentException.class, () -> service.changePrice(999, new BigDecimal("1.00")));
        assertTrue("no order must have been created", service.orders().isEmpty());
        assertEquals("the menu must be unchanged", 6, service.menu().size());
    }
}
