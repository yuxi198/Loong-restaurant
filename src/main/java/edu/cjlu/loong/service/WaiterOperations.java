package edu.cjlu.loong.service;
import edu.cjlu.loong.model.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
/** Client-specific application port; implementations enforce domain rules before saving. */
public interface WaiterOperations extends OrderQueries {
    List<Integer> freeTables();
    Order createOrder(int table) throws IOException;
    void addItem(int orderId, int dishId, int quantity, String note) throws IOException;
    void editItem(int id, int line, int quantity, String note) throws IOException;
    void removeItem(int id, int line) throws IOException;
    void submit(int id) throws IOException;
    void confirmServing(int id) throws IOException;
    void checkout(int id, boolean paymentConfirmed) throws IOException;
}
