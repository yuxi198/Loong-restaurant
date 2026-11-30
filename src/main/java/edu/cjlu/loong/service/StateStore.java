package edu.cjlu.loong.service;
import edu.cjlu.loong.model.RestaurantState;
import java.io.IOException;
import java.util.function.UnaryOperator;
/** Single-process state boundary. Failed updates must leave the visible snapshot unchanged. */
public interface StateStore {
    RestaurantState snapshot();
    void update(UnaryOperator<RestaurantState> change) throws IOException;
}
