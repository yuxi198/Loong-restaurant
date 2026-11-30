package edu.cjlu.loong;

import edu.cjlu.loong.model.*;
import edu.cjlu.loong.persistence.*;
import edu.cjlu.loong.service.RestaurantService;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import static org.junit.Assert.*;

/** The same observable contract is exercised against file and in-memory implementations. */
@RunWith(Parameterized.class)
public class RepositoryContractTest {
    @Parameterized.Parameters(name = "{0}") public static Object[] implementations() {
        return new Object[] { "properties", "memory" };
    }
    @Parameterized.Parameter public String implementation;
    @Rule public TemporaryFolder temp = new TemporaryFolder();
    private RestaurantRepository repository;
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-10-13T10:00:00Z"), ZoneOffset.UTC);
    private static final class MemoryRepository implements RestaurantRepository {
        private RestaurantState state = RestaurantState.initial();
        public RestaurantState load() { return state; }
        public void save(RestaurantState state) { this.state = state; }
    }
    @Before public void setup() {
        repository = implementation.equals("properties")
            ? new PropertiesRestaurantRepository(temp.getRoot().toPath().resolve("state.properties"))
            : new MemoryRepository();
    }
    @Test public void newSourceReturnsValidInitialSnapshot() throws Exception {
        assertEquals(RestaurantState.initial(), repository.load());
        assertEquals(repository.load(), repository.load());
    }
    @Test public void saveReplacesSnapshotWithoutMutatingEarlierValues() throws Exception {
        RestaurantState before = repository.load();
        Order order = Order.draft(1, 2, LocalDateTime.now(CLOCK))
            .add(new OrderItem(1, "Kung Pao Chicken", new BigDecimal("32.00"), 2, "不要辣 = mild : \\"));
        RestaurantState updated = new RestaurantState(before.menu(), List.of(order), 2);
        repository.save(updated);
        assertEquals(updated, repository.load());
        assertTrue(before.orders().isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> repository.load().orders().clear());
        repository.save(before);
        assertEquals(before, repository.load());
    }
    @Test public void identicalClientCompletesAndRestoresLifecycle() throws Exception {
        RestaurantService service = new RestaurantService(repository, CLOCK);
        int id = service.createOrder(1).id();
        service.addItem(id, 1, 2, "Less spicy");
        service.submit(id); service.startPreparing(id); service.markReady(id);
        service.confirmServing(id); service.checkout(id, true);
        RestaurantService restored = new RestaurantService(repository, CLOCK);
        assertEquals(service.orders(), restored.orders());
        assertEquals(OrderStatus.PAID, restored.order(id).status());
        assertEquals(new BigDecimal("64.00"), restored.order(id).total());
        assertEquals(2, restored.createOrder(1).id());
    }
}
