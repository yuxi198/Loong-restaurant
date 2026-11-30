package edu.cjlu.loong;

import edu.cjlu.loong.model.*;
import edu.cjlu.loong.persistence.RestaurantRepository;
import edu.cjlu.loong.service.*;
import edu.cjlu.loong.ui.*;
import java.io.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class SolidDesignTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-10-13T10:00:00Z"), ZoneOffset.UTC);
    private static final class SwitchableRepository implements RestaurantRepository {
        RestaurantState state = RestaurantState.initial();
        boolean fail;
        public RestaurantState load() { return state; }
        public void save(RestaurantState candidate) throws IOException {
            if (fail) throw new IOException("simulated unavailable storage");
            state = candidate;
        }
    }
    @Test public void separateServicesSeeOneCommittedStateAndRetainHistoricalPrices() throws Exception {
        var repository = new SwitchableRepository();
        StateStore store = new RepositoryStateStore(repository);
        MenuAdministration menu = new MenuService(store);
        WaiterOperations waiter = new OrderService(store, CLOCK);
        menu.addDish("Soup", "Side", new BigDecimal("12.00"));
        int id = waiter.createOrder(1).id(); waiter.addItem(id, 7, 2, "");
        menu.changePrice(7, new BigDecimal("15.00")); waiter.addItem(id, 7, 1, "");
        assertEquals(new BigDecimal("39.00"), waiter.order(id).total());
        assertEquals(new BigDecimal("15.00"), menu.menu().get(6).price());
        assertEquals(store.snapshot(), repository.load());
        assertFalse(waiter.freeTables().contains(1));
    }
    @Test public void failedMenuAndOrderSavesDoNotPublishOrConsumeIdsThenRecover() throws Exception {
        var repository = new SwitchableRepository();
        StateStore store = new RepositoryStateStore(repository);
        MenuAdministration menu = new MenuService(store);
        WaiterOperations waiter = new OrderService(store, CLOCK);
        RestaurantState initial = store.snapshot(); repository.fail = true;
        assertThrows(IOException.class, () -> menu.addDish("Soup", "Side", BigDecimal.TEN));
        assertThrows(IOException.class, () -> waiter.createOrder(1));
        assertSame(initial, store.snapshot()); assertEquals(initial, repository.load());
        repository.fail = false;
        menu.addDish("Soup", "Side", BigDecimal.TEN);
        assertEquals(7, menu.menu().get(6).id()); assertEquals(1, waiter.createOrder(1).id());
        assertEquals(store.snapshot(), repository.load());
    }
    @Test public void registeredWorkspaceRunsAndStaysAfterFailureWithoutRouterChanges() {
        StringWriter output = new StringWriter();
        var session = new ConsoleSession(new StringReader("1\n0\n"), output);
        int[] calls = { 0 };
        Workspace extension = new Workspace() {
            public String label() { return "Inventory workspace"; }
            public boolean show() throws IOException {
                calls[0]++;
                if (calls[0] == 1) throw new IOException("test failure");
                return false;
            }
        };
        OrderQueries queries = new OrderQueries() {
            public List<Order> orders() { return List.of(); }
            public Order order(int id) { throw new IllegalArgumentException("Order not found"); }
        };
        new ConsoleUi(List.of(extension), queries, session).run();
        assertEquals(2, calls[0]);
        assertTrue(output.toString().contains("1 Inventory workspace"));
        assertTrue(output.toString().contains("Save failed; change was not applied"));
        assertTrue(output.toString().contains("Goodbye"));
    }
    @Test public void kitchenCanRunWithOnlyItsOwnPort() throws Exception {
        Order pending = Order.draft(7, 1, LocalDateTime.now(CLOCK))
            .add(new OrderItem(1, "Chicken", BigDecimal.TEN, 1, ""))
            .advance(OrderStatus.PENDING, LocalDateTime.now(CLOCK));
        int[] started = { 0 };
        KitchenOperations kitchen = new KitchenOperations() {
            public List<Order> kitchenQueue() { return List.of(pending); }
            public void startPreparing(int id) { started[0] = id; }
            public void markReady(int id) { fail("Unexpected operation"); }
        };
        StringWriter output = new StringWriter();
        var session = new ConsoleSession(new StringReader("1\n7\n"), output);
        assertTrue(new KitchenWorkspace(kitchen, session).show());
        assertEquals(7, started[0]); assertTrue(output.toString().contains("Selectable order IDs: [7]"));
    }
    @Test public void waiterNeedsOnlyReadAccessToMenu() throws Exception {
        var service = new RestaurantService(new SwitchableRepository(), CLOCK);
        int id = service.createOrder(1).id();
        MenuCatalog readOnly = () -> service.menu();
        StringWriter output = new StringWriter();
        var session = new ConsoleSession(new StringReader("2\n" + id + "\n1\n2\nMild\n"), output);
        assertTrue(new WaiterWorkspace(service.waiter(), readOnly, session).show());
        assertEquals(new BigDecimal("64.00"), service.order(id).total());
        assertEquals("Mild", service.order(id).items().get(0).note());
    }
}
