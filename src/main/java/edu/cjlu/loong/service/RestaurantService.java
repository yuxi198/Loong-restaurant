package edu.cjlu.loong.service;

import edu.cjlu.loong.model.MenuItem;
import edu.cjlu.loong.model.Order;
import edu.cjlu.loong.persistence.MenuDao;
import edu.cjlu.loong.persistence.OrderDao;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.Objects;

/**
 * Compatibility facade and service assembly. Business rules belong to the delegated services.
 *
 * <p>Both the menu and the orders are persisted through their DAOs, so this class no longer knows
 * that a snapshot file ever existed. The composition root decides which implementations are used.
 */
public final class RestaurantService {

    private final MenuService menuService;
    private final OrderService orderService;

    public RestaurantService(MenuDao menuDao, OrderDao orderDao, Clock clock) {
        Objects.requireNonNull(menuDao, "menuDao");
        Objects.requireNonNull(orderDao, "orderDao");
        Objects.requireNonNull(clock, "clock");
        this.menuService = new MenuService(menuDao);
        this.orderService = new OrderService(orderDao, menuService, clock);
    }

    public MenuAdministration administration() { return menuService; }

    public WaiterOperations waiter() { return orderService; }

    public KitchenOperations kitchen() { return orderService; }

    /** Registration port for screens that must refresh when an order changes, instead of polling. */
    public OrderEvents orderEvents() { return orderService; }

    /** Read-only reporting port for the settled bills. */
    public OrderHistory history() { return orderService; }

    public List<MenuItem> menu() { return menuService.menu(); }

    public List<Order> orders() { return orderService.orders(); }

    public Order order(int id) { return orderService.order(id); }

    public void addDish(String name, String category, BigDecimal price) throws IOException {
        menuService.addDish(name, category, price);
    }

    public void changePrice(int id, BigDecimal price) throws IOException {
        menuService.changePrice(id, price);
    }

    public void setAvailability(int id, boolean available) throws IOException {
        menuService.setAvailability(id, available);
    }

    public void deleteDish(int id) throws IOException {
        menuService.deleteDish(id);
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
}
