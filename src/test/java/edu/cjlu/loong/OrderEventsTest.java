package edu.cjlu.loong;

import edu.cjlu.loong.fake.InMemoryMenuDao;
import edu.cjlu.loong.fake.InMemoryOrderDao;
import edu.cjlu.loong.model.OrderStatus;
import edu.cjlu.loong.model.SampleMenu;
import edu.cjlu.loong.service.OrderListener;
import edu.cjlu.loong.service.RestaurantService;
import org.junit.Before;
import org.junit.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

/**
 * The kitchen board refreshes from order events rather than from a timer, so the notification has
 * to be exact: fired once per stored change, and never for a rejected one.
 */
public class OrderEventsTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-03T10:00:00Z"), ZoneOffset.UTC);

    private RestaurantService service;
    private final List<Integer> notified = new ArrayList<>();

    @Before
    public void subscribe() {
        service = new RestaurantService(new InMemoryMenuDao(SampleMenu.dishes()),
                new InMemoryOrderDao(), CLOCK);
        service.orderEvents().addListener(notified::add);
    }

    @Test
    public void everyStoredChangeNotifiesTheListenerOnce() throws Exception {
        int id = service.createOrder(1).id();
        assertEquals(List.of(id), notified);

        service.addItem(id, 1, 2, "");
        service.submit(id);
        service.startPreparing(id);
        service.markReady(id);
        service.confirmServing(id);
        service.checkout(id, true);

        assertEquals("one notification per stored change", 7, notified.size());
        assertTrue("every notification names the order", notified.stream().allMatch(value -> value == id));
    }

    @Test
    public void rejectedMovesDoNotNotify() throws Exception {
        int id = service.createOrder(1).id();
        notified.clear();

        assertThrows(IllegalArgumentException.class, () -> service.markReady(id));
        assertThrows(IllegalArgumentException.class, () -> service.checkout(id, false));
        service.addItem(id, 1, 1, "");
        notified.clear();
        assertThrows(IllegalArgumentException.class, () -> service.addItem(id, 6, 1, ""));

        assertEquals("a rejected operation must not wake the kitchen board", 0, notified.size());
    }

    @Test
    public void removingTheListenerStopsNotifications() throws Exception {
        List<Integer> other = new ArrayList<>();
        OrderListener listener = other::add;
        service.orderEvents().addListener(listener);
        service.orderEvents().removeListener(listener);

        int id = service.createOrder(1).id();
        service.addItem(id, 1, 1, "");
        service.submit(id);

        assertEquals("the removed listener must be silent", 0, other.size());
        assertEquals("the remaining listener still works", 3, notified.size());
    }

    @Test
    public void moneyAndStatusSurviveTheRoundTripThatTriggersTheEvents() throws Exception {
        int id = service.createOrder(1).id();
        service.addItem(id, 1, 2, "Less spicy");
        service.submit(id);

        assertEquals(OrderStatus.PENDING, service.order(id).status());
        assertEquals(0, new BigDecimal("64.00").compareTo(service.order(id).total()));
    }
}
