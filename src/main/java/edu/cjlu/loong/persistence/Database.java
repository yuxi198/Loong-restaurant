package edu.cjlu.loong.persistence;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Collections;
import java.util.Objects;

/**
 * Owns the embedded Derby database for the whole process.
 *
 * <p>Embedded mode runs the engine inside this JVM: nothing is installed and no database
 * service is started. The database itself is a directory that is created on first launch.
 *
 * <p>One connection is held for the process, which is enough for a single-user desktop
 * application but means callers must not use it from several threads at once. The Swing
 * layer performs database work on one worker thread rather than on the event dispatch
 * thread.
 *
 * <p>Closing is idempotent and shuts the engine down, which is what removes the Derby
 * lock file. A shutdown hook performs the same work when the JVM exits normally.
 */
public final class Database {

    /** Default location: a directory created on first launch and excluded from version control. */
    public static final String DEFAULT_URL = "jdbc:derby:data/loongdb;create=true;user=APP";

    private static final String ENGINE_SHUTDOWN_URL = "jdbc:derby:;shutdown=true";
    private static final String DERBY_LOG_FILE = "data/derby.log";

    private static Database instance;
    private static boolean shutdownHookRegistered;

    private final String url;
    private final Connection connection;
    private boolean closed;

    private Database(String url) throws SQLException {
        this.url = Objects.requireNonNull(url, "url");
        prepareWorkingDirectory();
        loadDriver();

        // Assign to a local first: a failure here must not leave a half-built object.
        Connection opened = DriverManager.getConnection(url);
        try {
            SchemaInitializer.initialise(opened);
        } catch (SQLException | RuntimeException failure) {
            closeQuietly(opened);
            throw failure;
        }
        this.connection = opened;
    }

    /**
     * Opens a database at the given JDBC URL and creates the schema when the database is new.
     *
     * @throws IllegalStateException when a database is already open in this process
     */
    public static synchronized Database open(String url) throws SQLException {
        if (instance != null) {
            throw new IllegalStateException("A database is already open in this process.");
        }
        Database opened = new Database(url);
        instance = opened;
        registerShutdownHook();
        return opened;
    }

    /** Returns the open database, opening the default one on first use. */
    public static synchronized Database getInstance() throws SQLException {
        return instance != null ? instance : open(DEFAULT_URL);
    }

    /** The shared connection. Callers must not close it. */
    public Connection connection() {
        if (closed) {
            throw new IllegalStateException("The database is already closed.");
        }
        return connection;
    }

    public String url() {
        return url;
    }

    /** Closes the connection and shuts the engine down, which releases the lock file. */
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        closeQuietly(connection);
        shutdownEngine();
        synchronized (Database.class) {
            if (instance == this) {
                instance = null;
            }
        }
    }

    /** Closes the current database if there is one; safe to call from a shutdown hook. */
    public static synchronized void closeCurrent() {
        if (instance != null) {
            instance.close();
        }
    }

    private static void closeQuietly(Connection connection) {
        try {
            connection.close();
        } catch (SQLException ignored) {
            // The connection is being discarded either way.
        }
    }

    /**
     * Derby reports a successful shutdown by throwing: 08006 for one database, XJ015 for the
     * engine. Treating either as an error would make a clean exit look like a crash.
     */
    private static void shutdownEngine() {
        try (Connection ignored = DriverManager.getConnection(ENGINE_SHUTDOWN_URL)) {
            System.err.println("Derby shutdown did not raise its documented signal.");
        } catch (SQLException expected) {
            String state = expected.getSQLState();
            if (!"08006".equals(state) && !"XJ015".equals(state)) {
                System.err.println("Derby shutdown reported " + state + ": " + expected.getMessage());
            }
        }
    }

    private static void registerShutdownHook() {
        if (shutdownHookRegistered) {
            return;
        }
        Runtime.getRuntime().addShutdownHook(new Thread(Database::closeCurrent, "derby-shutdown"));
        shutdownHookRegistered = true;
    }

    /** Keeps the engine log out of the project root; it is only written after a fatal error. */
    private static void prepareWorkingDirectory() {
        try {
            Files.createDirectories(Path.of("data"));
            System.setProperty("derby.stream.error.file", DERBY_LOG_FILE);
        } catch (IOException ignored) {
            // Derby falls back to its default log location, which is not fatal.
        }
    }

    private static void loadDriver() {
        try {
            // Explicit loading keeps the shaded jar working even without the service entry.
            Class.forName("org.apache.derby.jdbc.EmbeddedDriver");
            // Closing the database shuts the engine down, and Derby then deregisters its own
            // driver from DriverManager. Loading the class again does nothing because the
            // class is already initialised, so a second open in the same JVM would fail with
            // "No suitable driver found" unless the driver is registered again here.
            if (!derbyDriverRegistered()) {
                DriverManager.registerDriver(new org.apache.derby.jdbc.EmbeddedDriver());
            }
        } catch (ClassNotFoundException | SQLException e) {
            throw new IllegalStateException("The Derby driver is not on the classpath.", e);
        }
    }

    private static boolean derbyDriverRegistered() {
        for (Driver driver : Collections.list(DriverManager.getDrivers())) {
            try {
                if (driver.acceptsURL("jdbc:derby:probe")) {
                    return true;
                }
            } catch (SQLException ignored) {
                // A driver that cannot parse the probe URL is simply not the one we need.
            }
        }
        return false;
    }
}
