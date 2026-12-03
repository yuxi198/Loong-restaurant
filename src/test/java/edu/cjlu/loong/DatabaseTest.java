package edu.cjlu.loong;

import edu.cjlu.loong.persistence.Database;
import org.junit.After;
import org.junit.Test;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

/**
 * Verifies the database lifecycle rather than the business rules: the schema is created on
 * first launch, data survives a restart, and closing releases the Derby lock file.
 *
 * <p>Each test owns a separate database directory under target/ so a failing test cannot
 * affect the next one, and no database is shared with the real application data.
 */
public class DatabaseTest {

    private final Path databaseDirectory =
            Path.of("target", "db-test-" + UUID.randomUUID().toString().substring(0, 8));

    @After
    public void closeDatabase() {
        Database.closeCurrent();
    }

    private String url() {
        return "jdbc:derby:" + databaseDirectory.toAbsolutePath().toString().replace('\\', '/')
                + ";create=true;user=APP";
    }

    @Test
    public void openingCreatesEveryTableAndTheOrderSequence() throws Exception {
        Database database = Database.open(url());

        for (String table : new String[]{"MENU_ITEM", "ORDERS", "ORDER_LINE"}) {
            assertTrue("missing table " + table, tableExists(database.connection(), table));
        }
        assertTrue("missing sequence ORDER_SEQ", sequenceExists(database.connection()));
    }

    @Test
    public void reopeningKeepsTheRowsAlreadyStored() throws Exception {
        Database first = Database.open(url());
        insertDish(first.connection(), 1, "Kung Pao Chicken", "32.00");
        first.close();

        Database reopened = Database.open(url());

        assertEquals("a restart must not lose stored rows", 1, count(reopened.connection(), "MENU_ITEM"));
        assertEquals("the stored price must come back unchanged",
                0, new BigDecimal("32.00").compareTo(priceOf(reopened.connection(), 1)));
    }

    @Test
    public void closingRemovesTheDerbyLockFile() throws Exception {
        Database database = Database.open(url());
        Path lock = databaseDirectory.resolve("db.lck");

        assertTrue("Derby holds the database lock while it is open", Files.exists(lock));

        database.close();

        assertFalse("closing must release the lock so the next launch can open the database",
                Files.exists(lock));
    }

    @Test
    public void menuTableStoresExactPricesAndAvailability() throws Exception {
        Database database = Database.open(url());
        insertDish(database.connection(), 7, "Mapo Tofu", "24.00");

        try (Statement statement = database.connection().createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT NAME, PRICE, AVAILABLE FROM MENU_ITEM WHERE ITEM_ID = 7")) {

            assertTrue("the inserted dish must be readable", result.next());
            assertEquals("Mapo Tofu", result.getString(1));
            assertEquals("DECIMAL(10,2) must keep cents exactly",
                    0, new BigDecimal("24.00").compareTo(result.getBigDecimal(2)));
            assertTrue("BOOLEAN must survive the round trip", result.getBoolean(3));
        }
    }

    @Test
    public void secondOpenIsRejectedWhileTheFirstIsStillOpen() throws Exception {
        Database.open(url());

        assertThrows("one process must not open a second database on top of the first",
                IllegalStateException.class, () -> Database.open(url()));
    }

    // ------------------------------------------------------------- helpers

    private static void insertDish(Connection connection, int id, String name, String price)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO MENU_ITEM (ITEM_ID, NAME, CATEGORY, PRICE, AVAILABLE) VALUES (?,?,?,?,?)")) {
            statement.setInt(1, id);
            statement.setString(2, name);
            statement.setString(3, "Main");
            statement.setBigDecimal(4, new BigDecimal(price));
            statement.setBoolean(5, true);
            statement.executeUpdate();
        }
    }

    private static int count(Connection connection, String table) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            result.next();
            return result.getInt(1);
        }
    }

    private static BigDecimal priceOf(Connection connection, int itemId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT PRICE FROM MENU_ITEM WHERE ITEM_ID = ?")) {
            statement.setInt(1, itemId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getBigDecimal(1) : null;
            }
        }
    }

    private static boolean tableExists(Connection connection, String table) throws SQLException {
        try (ResultSet result = connection.getMetaData()
                .getTables(null, "APP", table, new String[]{"TABLE"})) {
            return result.next();
        }
    }

    private static boolean sequenceExists(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT(*) FROM SYS.SYSSEQUENCES WHERE SEQUENCENAME = 'ORDER_SEQ'");
             ResultSet result = statement.executeQuery()) {
            return result.next() && result.getInt(1) > 0;
        }
    }
}
