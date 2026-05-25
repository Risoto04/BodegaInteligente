package es.us.dad.vertx.repository;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseManager {
    private static final String DB_URL = "jdbc:sqlite:winecellar.db";

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(DB_URL);
    }

    public static void initializeDatabase() {
        try (Connection conn = getConnection();
             Statement statement = conn.createStatement()) {
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS sensor_readings (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        home_id TEXT NOT NULL,
                        sensor_id TEXT NOT NULL,
                        temperature REAL NOT NULL,
                        humidity REAL,
                        timestamp INTEGER NOT NULL
                    )
                    """);

            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS gradient_events (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        home_id TEXT NOT NULL,
                        sensor_id TEXT NOT NULL,
                        actuator_id TEXT NOT NULL,
                        gradient REAL NOT NULL,
                        max_gradient REAL NOT NULL,
                        command TEXT NOT NULL,
                        reason TEXT NOT NULL,
                        timestamp INTEGER NOT NULL
                    )
                    """);

            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS gradient_limits (
                        home_id TEXT PRIMARY KEY,
                        max_gradient REAL NOT NULL,
                        updated_at INTEGER NOT NULL
                    )
                    """);

            statement.executeUpdate("""
                    CREATE INDEX IF NOT EXISTS idx_sensor_readings_home_id
                    ON sensor_readings(home_id)
                    """);

            statement.executeUpdate("""
                    CREATE INDEX IF NOT EXISTS idx_gradient_events_home_id
                    ON gradient_events(home_id)
                    """);
        } catch (SQLException e) {
            System.err.println("[DB] Error initializing SQLite database: " + e.getMessage());
            throw new IllegalStateException("Could not initialize SQLite database", e);
        }
    }
}
