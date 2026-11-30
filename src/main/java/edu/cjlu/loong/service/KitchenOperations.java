package edu.cjlu.loong.service;
import edu.cjlu.loong.model.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
/** Client-specific application port; implementations enforce domain rules before saving. */
public interface KitchenOperations {
    List<Order> kitchenQueue();
    void startPreparing(int id) throws IOException;
    void markReady(int id) throws IOException;
}
