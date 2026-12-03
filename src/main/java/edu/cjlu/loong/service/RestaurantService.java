package edu.cjlu.loong.service;

import edu.cjlu.loong.model.MenuItem;
import edu.cjlu.loong.model.Order;
import edu.cjlu.loong.model.RestaurantState;
import edu.cjlu.loong.persistence.MenuDao;
import edu.cjlu.loong.persistence.RestaurantRepository;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.Objects;

/**
 * Compatibility facade and service assembly. Business rules belong to the delegated services.
 *
 * <p>The menu is persisted through {@link MenuDao}. Orders still use the snapshot repository until
 * order persistence moves to JDBC; while both storages coexist the snapshot keeps a copy of the
 * menu, so a saved order can still resolve the dishes it references. That mirror disappears with
 * the snapshot itself in the next round.
 */
public final class RestaurantService {

    private final MenuService menuService;
    private final OrderService orderService;
    private final StateStore store;
    private final boolean mirrorMenuIntoSnapshot;

    /** Snapshot-backed assembly used by the console UI and the existing regression tests. */
    public RestaurantService(RestaurantRepository repository, Clock clock) throws IOException {
        this(new RepositoryStateStore(repository), null, clock, false);
    }

    /** Database-backed assembly: the menu lives in Derby, orders still in the snapshot file. */
    public RestaurantService(RestaurantRepository repository, MenuDao menuDao, Clock clock) throws IOException {
        this(new RepositoryStateStore(repository), Objects.requireNonNull(menuDao, "menuDao"), clock, true);
    }

    private RestaurantService(StateStore store, MenuDao menuDao, Clock clock, boolean mirrorMenuIntoSnapshot) {
        this.store = store;
        this.mirrorMenuIntoSnapshot = mirrorMenuIntoSnapshot;
        this.menuService = new MenuService(menuDao != null ? menuDao : new StateStoreMenuDao(store));
        this.orderService = new OrderService(store, menuService, clock);
    }

    public MenuAdministration administration() { return menuService; }

    public WaiterOperations waiter() { return orderService; }

    public KitchenOperations kitchen() { return orderService; }

    public List<MenuItem> menu() { return menuService.menu(); }

    public List<Order> orders() { return orderService.orders(); }

    public Order order(int id) { return orderService.order(id); }

    public void addDish(String name, String category, BigDecimal price) throws IOException {
        menuService.addDish(name, category, price);
        mirrorMenu();
    }

    public void changePrice(int id, BigDecimal price) throws IOException {
        menuService.changePrice(id, price);
        mirrorMenu();
    }

    public void setAvailability(int id, boolean available) throws IOException {
        menuService.setAvailability(id, available);
        mirrorMenu();
    }

    public Order createOrder(int table) throws IOException { return orderService.createOrder(table); }

    public void addItem(int orderId, int dishId, int quantity, String note) throws IOException { orderService.addItem(orderId, dishId, quantity, note); }

    public void editItem(int id, int line, int quantity, String note) throws IOException { orderService.editItem(id, line, quantity, note); }

    public void removeItem(int id, int line) throws IOException { orderService.removeItem(id, line); }

    public void submit(int id) throws IOException { orderService.submit(id); }

    public void startPreparing(int id) throws IOException { orderService.startPreparing(id); }

    public void markReady(int id) throws IOException { orderService.markReady(id); }

    public void confirmServing(int id) throws IOException { orderService.confirmServing(id); }

    public void checkout(int id, boolean paymentConfirmed) throws IOException { orderService.checkout(id, paymentConfirmed); }

    public List<Order> kitchenQueue() { return orderService.kitchenQueue(); }

    private void mirrorMenu() throws IOException {
        if (!mirrorMenuIntoSnapshot) {
            return;
        }
        store.update(state -> new RestaurantState(menuService.menu(), state.orders(), state.nextOrderId()));
    }
}
