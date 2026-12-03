package edu.cjlu.loong.persistence;

import edu.cjlu.loong.model.MenuItem;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Data-access contract for the menu.
 *
 * <p>The service layer only sees this interface, so the storage can be a snapshot file during the
 * transition and an embedded Derby database in the application. Implementations report storage
 * failures as {@link IOException}; rule violations are the caller's responsibility.
 */
public interface MenuDao {

    /** Every dish, ordered by ID so the user interface is stable between refreshes. */
    List<MenuItem> findAll() throws IOException;

    /** One dish, or an empty result when the ID does not exist. */
    Optional<MenuItem> findById(int id) throws IOException;

    /** Adds a dish. The caller has already validated it. */
    void insert(MenuItem item) throws IOException;

    /** Changes the price of an existing dish. */
    void updatePrice(int id, BigDecimal price) throws IOException;

    /** Marks a dish as available or sold out. */
    void updateAvailability(int id, boolean available) throws IOException;

    /**
     * Removes a dish. Implementations reject the removal when an order still refers to the dish,
     * because deleting it would break a stored bill.
     */
    void delete(int id) throws IOException;

    /** Next free dish ID, so the caller does not have to read the whole menu. */
    int nextId() throws IOException;
}
