package edu.cjlu.loong.persistence;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Creates the Derby schema on first launch and verifies it afterwards.
 *
 * <p>Derby has no "CREATE TABLE IF NOT EXISTS", so the script is only run when the first
 * table is absent. Running it on an existing database would fail with "object already
 * exists" and would also reset nothing, which is the behaviour we want.
 */
public final class SchemaInitializer {

    /** Tables the application needs, in creation order. */
    public static final List<String> TABLES = List.of("MENU_ITEM", "ORDERS", "ORDER_LINE");

    /** Sequence used for order numbers, replacing the counter that used to live in the data file. */
    public static final String SEQUENCE = "ORDER_SEQ";

    private static final String SCRIPT = "/sql/schema.sql";
    private static final String SCHEMA = "APP";

    private SchemaInitializer() {
    }

    /** Creates the schema when it is missing, then verifies the result. */
    public static void initialise(Connection connection) throws SQLException {
        if (!tableExists(connection, TABLES.get(0))) {
            for (String statement : statements()) {
                try (Statement jdbc = connection.createStatement()) {
                    jdbc.executeUpdate(statement);
                }
            }
        }
        verify(connection);
    }

    /** Fails when a required table or the sequence is missing. */
    public static void verify(Connection connection) throws SQLException {
        List<String> missing = new ArrayList<>();
        for (String table : TABLES) {
            if (!tableExists(connection, table)) {
                missing.add(table);
            }
        }
        if (!missing.isEmpty()) {
            throw new IllegalStateException("Database schema is incomplete, missing tables: " + missing);
        }
        if (!sequenceExists(connection, SEQUENCE)) {
            throw new IllegalStateException("Database schema is incomplete, missing sequence " + SEQUENCE);
        }
    }

    static boolean tableExists(Connection connection, String table) throws SQLException {
        DatabaseMetaData metaData = connection.getMetaData();
        try (ResultSet tables = metaData.getTables(null, SCHEMA, table, new String[]{"TABLE"})) {
            return tables.next();
        }
    }

    static boolean sequenceExists(Connection connection, String name) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT(*) FROM SYS.SYSSEQUENCES WHERE SEQUENCENAME = ?")) {
            statement.setString(1, name);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() && result.getInt(1) > 0;
            }
        }
    }

    /** Reads the script from the classpath, drops comment lines and splits it on semicolons. */
    private static List<String> statements() {
        String text;
        try (InputStream input = SchemaInitializer.class.getResourceAsStream(SCRIPT)) {
            if (input == null) {
                throw new IllegalStateException("Schema script not found on the classpath: " + SCRIPT);
            }
            text = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read the schema script " + SCRIPT, e);
        }

        StringBuilder cleaned = new StringBuilder();
        for (String line : text.split("\\R")) {
            String trimmed = line.strip();
            if (trimmed.isEmpty() || trimmed.startsWith("--")) {
                continue;
            }
            cleaned.append(trimmed).append('\n');
        }

        List<String> statements = new ArrayList<>();
        for (String candidate : cleaned.toString().split(";")) {
            String statement = candidate.strip();
            if (!statement.isEmpty()) {
                statements.add(statement);
            }
        }
        return statements;
    }
}
