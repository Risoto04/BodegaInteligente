package es.us.dad.vertx.repository;

import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

public class GradientLimitRepository {

    public void upsert(String homeId, double maxGradient) throws SQLException {
        String sql = """
                INSERT OR REPLACE INTO gradient_limits (home_id, max_gradient, updated_at)
                VALUES (?, ?, ?)
                """;

        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, homeId);
            ps.setDouble(2, maxGradient);
            ps.setLong(3, System.currentTimeMillis());
            ps.executeUpdate();
        }
    }

    public Double findByHomeId(String homeId) {
        String sql = """
                SELECT max_gradient
                FROM gradient_limits
                WHERE home_id = ?
                """;

        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, homeId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getDouble("max_gradient");
                }
            }
        } catch (SQLException e) {
            System.err.println("[DB] Error finding gradient limit homeId=" + homeId + ": " + e.getMessage());
        }

        return null;
    }

    public JsonArray findAll() {
        JsonArray limits = new JsonArray();
        String sql = """
                SELECT home_id, max_gradient, updated_at
                FROM gradient_limits
                ORDER BY home_id
                """;

        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                limits.add(new JsonObject()
                        .put("homeId", rs.getString("home_id"))
                        .put("maxGradient", rs.getDouble("max_gradient"))
                        .put("updatedAt", rs.getLong("updated_at")));
            }
        } catch (SQLException e) {
            System.err.println("[DB] Error finding gradient limits: " + e.getMessage());
        }

        return limits;
    }

    public Map<String, Double> findAllAsMap() {
        Map<String, Double> limits = new HashMap<>();
        String sql = """
                SELECT home_id, max_gradient
                FROM gradient_limits
                """;

        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                limits.put(rs.getString("home_id"), rs.getDouble("max_gradient"));
            }
        } catch (SQLException e) {
            System.err.println("[DB] Error loading gradient limits: " + e.getMessage());
        }

        return limits;
    }
}
