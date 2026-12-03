package edu.cjlu.loong.service;
import edu.cjlu.loong.model.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
/** Client-specific application port; implementations enforce domain rules before saving. */
public interface MenuAdministration extends MenuCatalog {
    void addDish(String name, String category, BigDecimal price) throws IOException;
    void changePrice(int id, BigDecimal price) throws IOException;
    void setAvailability(int id, boolean available) throws IOException;
    /**
     * Removes a dish from the menu. A dish that appears on an existing order cannot be deleted,
     * because that would break the bill; such a dish should be marked sold out instead.
     */
    void deleteDish(int id) throws IOException;
}
