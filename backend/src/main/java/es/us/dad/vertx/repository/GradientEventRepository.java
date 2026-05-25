package es.us.dad.vertx.repository;

import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class GradientEventRepository {

    public void save(String homeId, String sensorId, String actuatorId, double gradient, double maxGradient,
                     String command, String reason, long timestamp) {
        String sql = """
                INSERT INTO gradient_events
                    (home_id, sensor_id, actuator_id, gradient, max_gradient, command, reason, timestamp)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;

        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, homeId);
            ps.setString(2, sensorId);
            ps.setString(3, actuatorId);
            ps.setDouble(4, gradient);
            ps.setDouble(5, maxGradient);
            ps.setString(6, command);
            ps.setString(7, reason);
            ps.setLong(8, timestamp);
            ps.executeUpdate();

            System.out.println("[DB] Gradient event saved homeId=" + homeId
                    + " sensorId=" + sensorId
                    + " command=" + command);
        } catch (SQLException e) {
            System.err.println("[DB] Error saving gradient event homeId=" + homeId
                    + " sensorId=" + sensorId
                    + ": " + e.getMessage());
        }
    }

    public JsonArray findByHomeId(String homeId) {
        JsonArray events = new JsonArray();
        String sql = """
                SELECT sensor_id, actuator_id, gradient, max_gradient, command, reason, timestamp
                FROM gradient_events
                WHERE home_id = ?
                ORDER BY timestamp DESC
                LIMIT 100
                """;

        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, homeId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    events.add(new JsonObject()
                            .put("sensorId", rs.getString("sensor_id"))
                            .put("actuatorId", rs.getString("actuator_id"))
                            .put("gradient", rs.getDouble("gradient"))
                            .put("maxGradient", rs.getDouble("max_gradient"))
                            .put("command", rs.getString("command"))
                            .put("reason", rs.getString("reason"))
                            .put("timestamp", rs.getLong("timestamp")));
                }
            }
        } catch (SQLException e) {
            System.err.println("[DB] Error finding gradient events homeId=" + homeId + ": " + e.getMessage());
        }

        return events;
    }
}
