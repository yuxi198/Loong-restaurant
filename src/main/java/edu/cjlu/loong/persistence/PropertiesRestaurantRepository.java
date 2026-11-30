package edu.cjlu.loong.persistence;

import edu.cjlu.loong.model.*;
import java.io.*;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.*;

/** UTF-8 Properties format, versioned and validated; no Java object deserialization. */
public final class PropertiesRestaurantRepository extends AbstractFileRepository {
    public PropertiesRestaurantRepository(Path path) { super(path); }
    private static String value(Properties p, String key) {
        String result = p.getProperty(key);
        if (result == null) throw new IllegalArgumentException("Missing key: " + key);
        return result;
    }
    private static int number(Properties p, String key) { return Integer.parseInt(value(p, key)); }
    private static int count(Properties p, String key, int max) {
        int n = number(p, key); if (n < 0 || n > max) throw new IllegalArgumentException("Invalid count: " + key); return n;
    }
    @Override protected RestaurantState decode(String text) throws IOException {
        Properties p = new Properties(); p.load(new StringReader(text));
        if (!value(p, "format").equals("loong-1")) throw new IOException("Unsupported data format.");
        List<MenuItem> menu = new ArrayList<>(); List<Order> orders = new ArrayList<>();
        for (int i = 0, n = count(p, "menu.count", 1000); i < n; i++) {
            String k = "menu." + i + "."; String available = value(p, k + "available");
            if (!Set.of("true", "false").contains(available)) throw new IllegalArgumentException("Invalid availability.");
            menu.add(new MenuItem(number(p,k+"id"), value(p,k+"name"), value(p,k+"category"), new BigDecimal(value(p,k+"price")), Boolean.parseBoolean(available)));
        }
        for (int i = 0, n = count(p,"orders.count",10000); i < n; i++) {
            String k = "order." + i + "."; List<OrderItem> items = new ArrayList<>();
            for (int j = 0, size = count(p,k+"items.count",100); j < size; j++) {
                String t=k+"item."+j+".";
                items.add(new OrderItem(number(p,t+"dish"),value(p,t+"name"),new BigDecimal(value(p,t+"price")),number(p,t+"quantity"),value(p,t+"note")));
            }
            String submitted=value(p,k+"submitted");
            try {
                orders.add(new Order(number(p,k+"id"),number(p,k+"table"),OrderStatus.valueOf(value(p,k+"status")),LocalDateTime.parse(value(p,k+"created")),submitted.isEmpty()?null:LocalDateTime.parse(submitted),items));
            } catch (java.time.DateTimeException ex) { throw new IOException("Invalid stored timestamp.", ex); }
        }
        return new RestaurantState(menu,orders,number(p,"nextOrderId"));
    }
    private static void put(Properties p,String k,Object v) { p.setProperty(k,String.valueOf(v)); }
    @Override protected String encode(RestaurantState state) throws IOException {
        Properties p=new Properties(); put(p,"format","loong-1");put(p,"nextOrderId",state.nextOrderId());put(p,"menu.count",state.menu().size());
        for(int i=0;i<state.menu().size();i++) {
            MenuItem m=state.menu().get(i);String k="menu."+i+".";
            put(p,k+"id",m.id());put(p,k+"name",m.name());put(p,k+"category",m.category());put(p,k+"price",m.price());put(p,k+"available",m.available());
        }
        put(p,"orders.count",state.orders().size());
        for(int i=0;i<state.orders().size();i++) {
            Order o=state.orders().get(i);String k="order."+i+".";
            put(p,k+"id",o.id());put(p,k+"table",o.tableNumber());put(p,k+"status",o.status());put(p,k+"created",o.createdAt());put(p,k+"submitted",o.submittedAt()==null?"":o.submittedAt());put(p,k+"items.count",o.items().size());
            for(int j=0;j<o.items().size();j++) {
                OrderItem item=o.items().get(j);String t=k+"item."+j+".";
                put(p,t+"dish",item.dishId());put(p,t+"name",item.dishName());put(p,t+"price",item.unitPrice());put(p,t+"quantity",item.quantity());put(p,t+"note",item.note());
            }
        }
        StringWriter writer=new StringWriter();p.store(writer,"Loong Restaurant - UTF-8 - schema loong-1");return writer.toString();
    }
}
