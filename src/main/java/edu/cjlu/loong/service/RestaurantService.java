package edu.cjlu.loong.service;
import edu.cjlu.loong.model.*;
import edu.cjlu.loong.persistence.RestaurantRepository;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
/** Compatibility facade and service assembly. Business rules belong to the delegated services. */
public final class RestaurantService {
    private final MenuAdministration menuService;
    private final WaiterOperations waiterService;
    private final KitchenOperations kitchenService;
    public RestaurantService(RestaurantRepository repository, Clock clock) throws IOException {
        StateStore store = new RepositoryStateStore(repository);
        menuService = new MenuService(store);
        OrderService orders = new OrderService(store, clock);
        waiterService = orders; kitchenService = orders;
    }
    public MenuAdministration administration() { return menuService; }
    public WaiterOperations waiter() { return waiterService; }
    public KitchenOperations kitchen() { return kitchenService; }
    public List<MenuItem> menu() { return menuService.menu(); }
    public List<Order> orders() { return waiterService.orders(); }
    public Order order(int id) { return waiterService.order(id); }
    public void addDish(String name, String category, BigDecimal price) throws IOException { menuService.addDish(name, category, price); }
    public void changePrice(int id, BigDecimal price) throws IOException { menuService.changePrice(id, price); }
    public void setAvailability(int id, boolean available) throws IOException { menuService.setAvailability(id, available); }
    public Order createOrder(int table) throws IOException { return waiterService.createOrder(table); }
    public void addItem(int orderId, int dishId, int quantity, String note) throws IOException { waiterService.addItem(orderId, dishId, quantity, note); }
    public void editItem(int id, int line, int quantity, String note) throws IOException { waiterService.editItem(id, line, quantity, note); }
    public void removeItem(int id, int line) throws IOException { waiterService.removeItem(id, line); }
    public void submit(int id) throws IOException { waiterService.submit(id); }
    public void startPreparing(int id) throws IOException { kitchenService.startPreparing(id); }
    public void markReady(int id) throws IOException { kitchenService.markReady(id); }
    public void confirmServing(int id) throws IOException { waiterService.confirmServing(id); }
    public void checkout(int id, boolean paymentConfirmed) throws IOException { waiterService.checkout(id, paymentConfirmed); }
    public List<Order> kitchenQueue() { return kitchenService.kitchenQueue(); }
}
