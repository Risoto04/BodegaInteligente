package es.us.dad.vertx.service;

import es.us.dad.vertx.models.WineCellarProcessingResult;
import es.us.dad.vertx.models.WineCellarReading;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;

import java.util.HashMap;
import java.util.Map;

public class WineCellarService {
    private static final double DEFAULT_MAX_GRADIENT = 1.5;
    private static final long MIN_DELTA_MILLIS = 30_000;

    private final Map<String, WineCellarReading> lastReadings = new HashMap<>();
    private final Map<String, Double> currentGradients = new HashMap<>();
    private final Map<String, Double> gradientLimits = new HashMap<>();
    private final Map<String, Boolean> coolerStates = new HashMap<>();

    public WineCellarService() {
    }

    public Map<String, WineCellarReading> getLastReadings() {
        return lastReadings;
    }

    public Map<String, Double> getCurrentGradients() {
        return currentGradients;
    }

    public Map<String, Double> getGradientLimits() {
        return gradientLimits;
    }

    public Map<String, Boolean> getCoolerStates() {
        return coolerStates;
    }

    public WineCellarProcessingResult processReading(WineCellarReading currentReading) {
        String sensorKey = buildSensorKey(currentReading.getHomeId(), currentReading.getSensorId());
        WineCellarReading previousReading = lastReadings.get(sensorKey);
        double maxGradient = getGradientLimit(currentReading.getHomeId());
        double recoveryGradient = calculateRecoveryGradient(maxGradient);
        boolean previousCoolerState = coolerStates.getOrDefault(currentReading.getHomeId(), false);

        if (previousReading == null) {
            lastReadings.put(sensorKey, currentReading);
            System.out.println("[WineCellar] First reading stored homeId=" + currentReading.getHomeId()
                    + " sensorId=" + currentReading.getSensorId()
                    + " temperature=" + currentReading.getTemperature());
            return new WineCellarProcessingResult(
                    currentReading.getHomeId(),
                    currentReading.getSensorId(),
                    false,
                    false,
                    false,
                    0.0,
                    round2(maxGradient),
                    round2(recoveryGradient),
                    previousCoolerState
            );
        }

        double deltaTemp = currentReading.getTemperature() - previousReading.getTemperature();
        long deltaMillis = currentReading.getTimestamp() - previousReading.getTimestamp();
        double deltaHours = deltaMillis / 3600000.0;

        if (deltaHours <= 0) {
            // Mantiene la lectura anterior como base porque un timestamp no creciente no es una muestra segura.
            System.out.println("[WineCellar] Ignored gradient calculation with invalid time delta homeId="
                    + currentReading.getHomeId()
                    + " sensorId=" + currentReading.getSensorId()
                    + " deltaMillis=" + deltaMillis);
            return new WineCellarProcessingResult(
                    currentReading.getHomeId(),
                    currentReading.getSensorId(),
                    false,
                    isCoolerActive(currentReading.getHomeId()),
                    false,
                    0.0,
                    round2(maxGradient),
                    round2(recoveryGradient),
                    previousCoolerState
            );
        }

        if (deltaMillis < MIN_DELTA_MILLIS) {
            // Evita extrapolar pocos segundos de ruido a una tasa horaria de temperatura.
            System.out.println("[WineCellar] Delta time too small homeId=" + currentReading.getHomeId()
                    + " sensorId=" + currentReading.getSensorId()
                    + " deltaMillis=" + deltaMillis
                    + " minDeltaMillis=" + MIN_DELTA_MILLIS);
            return new WineCellarProcessingResult(
                    currentReading.getHomeId(),
                    currentReading.getSensorId(),
                    false,
                    previousCoolerState,
                    false,
                    0.0,
                    round2(maxGradient),
                    round2(recoveryGradient),
                    previousCoolerState
            );
        }

        double rawGradient = deltaTemp / deltaHours;
        double gradient = round2(rawGradient);
        boolean shouldCool = calculateShouldCool(rawGradient, maxGradient, recoveryGradient, previousCoolerState);
        boolean stateChanged = previousCoolerState != shouldCool;

        currentGradients.put(sensorKey, gradient);
        coolerStates.put(currentReading.getHomeId(), shouldCool);
        lastReadings.put(sensorKey, currentReading);

        System.out.println("[WineCellar] homeId=" + currentReading.getHomeId()
                + " sensorId=" + currentReading.getSensorId()
                + " temperature=" + currentReading.getTemperature()
                + " gradient=" + gradient + "\u00B0C/h"
                + " maxGradient=" + round2(maxGradient)
                + " recoveryGradient=" + round2(recoveryGradient)
                + " previousState=" + previousCoolerState
                + " newState=" + shouldCool
                + " stateChanged=" + stateChanged);

        return new WineCellarProcessingResult(
                currentReading.getHomeId(),
                currentReading.getSensorId(),
                true,
                shouldCool,
                stateChanged,
                gradient,
                round2(maxGradient),
                round2(recoveryGradient),
                previousCoolerState
        );
    }

    public void saveReading(WineCellarReading reading) {
        lastReadings.put(buildSensorKey(reading.getHomeId(), reading.getSensorId()), reading);
    }

    public WineCellarReading getLastReading(String homeId, String sensorId) {
        return lastReadings.get(buildSensorKey(homeId, sensorId));
    }

    public JsonObject getStabilityStatus(String homeId) {
        JsonArray sensors = new JsonArray();
        double maxGradient = getGradientLimit(homeId);

        for (WineCellarReading reading : lastReadings.values()) {
            if (!homeId.equals(reading.getHomeId())) {
                continue;
            }

            String sensorKey = buildSensorKey(reading.getHomeId(), reading.getSensorId());
            Double gradient = currentGradients.get(sensorKey);
            double gradientValue = gradient != null ? round2(gradient) : 0.0;
            String status = gradient != null && gradient > maxGradient ? "UNSTABLE" : "STABLE";

            sensors.add(new JsonObject()
                    .put("sensorId", reading.getSensorId())
                    .put("temperature", round2(reading.getTemperature()))
                    .put("humidity", round2(reading.getHumidity()))
                    .put("gradient", gradientValue)
                    .put("status", status)
                    .put("lastUpdate", reading.getTimestamp()));
        }

        JsonObject status = new JsonObject()
                .put("homeId", homeId)
                .put("maxGradient", round2(maxGradient))
                .put("recoveryGradient", round2(calculateRecoveryGradient(maxGradient)))
                .put("coolingActive", isCoolerActive(homeId))
                .put("sensors", sensors);

        if (sensors.isEmpty()) {
            status.put("message", "No sensor data available for this home");
        }

        return status;
    }

    public Double getCurrentGradient(String homeId, String sensorId) {
        return currentGradients.get(buildSensorKey(homeId, sensorId));
    }

    public double getGradientLimit(String homeId) {
        return gradientLimits.getOrDefault(homeId, DEFAULT_MAX_GRADIENT);
    }

    public boolean isCoolerActive(String homeId) {
        return coolerStates.getOrDefault(homeId, false);
    }

    public void setGradientLimit(String homeId, double maxGradient) {
        gradientLimits.put(homeId, maxGradient);
    }

    public void loadGradientLimits(Map<String, Double> limits) {
        gradientLimits.putAll(limits);
    }

    public String buildSensorKey(String homeId, String sensorId) {
        return homeId + ":" + sensorId;
    }

    private boolean calculateShouldCool(double gradient, double maxGradient, double recoveryGradient, boolean previousCoolerState) {
        if (previousCoolerState) {
            return gradient >= recoveryGradient;
        }

        return gradient > maxGradient;
    }

    private double calculateRecoveryGradient(double maxGradient) {
        return maxGradient * 0.70;
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
