package es.us.dad.vertx.repository;

import es.us.dad.vertx.models.WineCellarReading;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class SensorReadingRepository {

    public void save(WineCellarReading reading) {
        String sql = """
                INSERT INTO sensor_readings (home_id, sensor_id, temperature, humidity, timestamp)
                VALUES (?, ?, ?, ?, ?)
                """;

        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, reading.getHomeId());
            ps.setString(2, reading.getSensorId());
            ps.setDouble(3, reading.getTemperature());
            ps.setDouble(4, reading.getHumidity());
            ps.setLong(5, reading.getTimestamp());
            ps.executeUpdate();

            System.out.println("[DB] Sensor reading saved homeId=" + reading.getHomeId()
                    + " sensorId=" + reading.getSensorId()
                    + " temperature=" + reading.getTemperature());
        } catch (SQLException e) {
            System.err.println("[DB] Error saving sensor reading homeId=" + reading.getHomeId()
                    + " sensorId=" + reading.getSensorId()
                    + ": " + e.getMessage());
        }
    }

    public JsonArray findByHomeId(String homeId) {
        JsonArray readings = new JsonArray();
        String sql = """
                SELECT sensor_id, temperature, humidity, timestamp
                FROM sensor_readings
                WHERE home_id = ?
                ORDER BY timestamp DESC
                LIMIT 100
                """;

        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, homeId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    readings.add(new JsonObject()
                            .put("sensorId", rs.getString("sensor_id"))
                            .put("temperature", rs.getDouble("temperature"))
                            .put("humidity", rs.getDouble("humidity"))
                            .put("timestamp", rs.getLong("timestamp")));
                }
            }
        } catch (SQLException e) {
            System.err.println("[DB] Error finding sensor readings homeId=" + homeId + ": " + e.getMessage());
        }

        return readings;
    }
}
