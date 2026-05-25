package es.us.dad.vertx;

import es.us.dad.vertx.models.WineCellarProcessingResult;
import es.us.dad.vertx.models.WineCellarReading;
import es.us.dad.vertx.repository.DatabaseManager;
import es.us.dad.vertx.repository.GradientEventRepository;
import es.us.dad.vertx.repository.GradientLimitRepository;
import es.us.dad.vertx.repository.SensorReadingRepository;
import es.us.dad.vertx.service.WineCellarService;
import io.vertx.core.AbstractVerticle;
import io.vertx.core.Promise;
import io.vertx.core.buffer.Buffer;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.web.Router;
import io.vertx.ext.web.RoutingContext;
import io.vertx.ext.web.handler.BodyHandler;
import io.vertx.mqtt.MqttClient;
import io.netty.handler.codec.mqtt.MqttQoS;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

public class SensorApiVerticle extends AbstractVerticle {

    private static final String WINE_CELLAR_AMBIENT_TOPIC = "home/+/winecellar/+/ambient";
    private static final String DEFAULT_ACTUATOR_ID = "cooler01";

    private MqttClient mqttClient;
    private boolean mqttConnected = false;
    // Estructura de estado en memoria volátil (K-V)
    private final Map<String, JsonObject> telemetryData = new HashMap<>();
    private final WineCellarService wineCellarService = new WineCellarService();
    private final SensorReadingRepository sensorReadingRepository = new SensorReadingRepository();
    private final GradientEventRepository gradientEventRepository = new GradientEventRepository();
    private final GradientLimitRepository gradientLimitRepository = new GradientLimitRepository();

    @Override
    public void start(Promise<Void> startPromise) {
        try {
            DatabaseManager.initializeDatabase();
            Map<String, Double> persistedLimits = gradientLimitRepository.findAllAsMap();
            wineCellarService.loadGradientLimits(persistedLimits);
            System.out.println("[DB] SQLite database initialized");
        } catch (Exception e) {
            startPromise.fail(e);
            return;
        }

        setupMqttClient()
                .compose(v -> setupHttpServer())
                .onSuccess(server -> {
                    System.out.println("✅ Servidor Híbrido: HTTP(8080) & MQTT desplegados.");
                    startPromise.complete();
                })
                .onFailure(err -> {
                    System.err.println("❌ Fallo estructural de inicio: " + err.getMessage());
                    startPromise.fail(err);
                });
    }

    private io.vertx.core.Future<Void> setupMqttClient() {
        Promise<Void> promise = Promise.promise();
        mqttClient = MqttClient.create(vertx);

        mqttClient.closeHandler(v -> {
            mqttConnected = false;
            System.out.println("[MQTT] Connection closed");
        });
        mqttClient.exceptionHandler(err -> {
            mqttConnected = false;
            System.out.println("[MQTT] Connection error: " + err.getMessage());
        });

        mqttClient.connect(1883, "localhost").onSuccess(conn -> {
            mqttConnected = true;
            mqttClient.publishHandler(message -> handleWineCellarReadingMessage(message.topicName(), message.payload()));
            mqttClient.subscribe(WINE_CELLAR_AMBIENT_TOPIC, MqttQoS.AT_LEAST_ONCE.value())
                    .onSuccess(grantedQos -> {
                        System.out.println("[MQTT] Subscribed to " + WINE_CELLAR_AMBIENT_TOPIC);
                        promise.complete();
                    })
                    .onFailure(err -> {
                        mqttConnected = false;
                        promise.fail(err);
                    });
        }).onFailure(err -> {
            mqttConnected = false;
            promise.fail(err);
        });

        return promise.future();
    }

    private void handleWineCellarReadingMessage(String topic, Buffer payloadBuffer) {
        String[] parts = topic.split("/");

        if (parts.length != 5
                || !"home".equals(parts[0])
                || parts[1].isBlank()
                || !"winecellar".equals(parts[2])
                || parts[3].isBlank()
                || !"ambient".equals(parts[4])) {
            System.out.println("[MQTT] Ignored message with invalid topic: " + topic);
            return;
        }

        String homeId = parts[1];
        String sensorId = parts[3];
        JsonObject payload;

        try {
            payload = new JsonObject(payloadBuffer.toString());
        } catch (Exception e) {
            System.out.println("[MQTT] Ignored message with invalid JSON payload on topic: " + topic);
            return;
        }

        Object temperatureValue = payload.getValue("temperature");
        Object humidityValue = payload.getValue("humidity");

        if (!(temperatureValue instanceof Number) || !(humidityValue instanceof Number)) {
            System.out.println("[MQTT] Ignored message with missing or non-numeric temperature/humidity on topic: " + topic);
            return;
        }

        double temperature = ((Number) temperatureValue).doubleValue();
        double humidity = ((Number) humidityValue).doubleValue();
        WineCellarReading reading = new WineCellarReading(
                homeId,
                sensorId,
                temperature,
                humidity,
                System.currentTimeMillis()
        );

        sensorReadingRepository.save(reading);
        WineCellarProcessingResult result = wineCellarService.processReading(reading);
        if (result.isGradientCalculated() && result.isStateChanged()) {
            publishCoolerCommand(
                    result.getHomeId(),
                    result.getSensorId(),
                    DEFAULT_ACTUATOR_ID,
                    result.isShouldCool(),
                    result.getGradient(),
                    result.getMaxGradient()
            );
        } else if (result.isGradientCalculated()) {
            System.out.println("[WineCellar] Cooler state unchanged homeId=" + result.getHomeId()
                    + " shouldCool=" + result.isShouldCool());
        }

        System.out.println("[MQTT] Reading received homeId=" + homeId
                + " sensorId=" + sensorId
                + " temperature=" + temperature
                + " humidity=" + humidity);
    }

    private void publishCoolerCommand(String homeId, String sensorId, String actuatorId, boolean shouldCool,
                                      double gradient, double maxGradient) {
        if (!mqttClient.isConnected()) {
            System.out.println("[MQTT] Cooler command not published because MQTT client is disconnected homeId=" + homeId);
            return;
        }

        String topic = "home/" + homeId + "/winecellar/" + actuatorId + "/command";
        String command = buildCoolerCommand(shouldCool);
        String reason = buildCoolerReason(shouldCool);
        JsonObject payload = new JsonObject()
                .put("command", command)
                .put("reason", reason)
                .put("gradient", gradient)
                .put("max_gradient", maxGradient);

        mqttClient.publish(topic, Buffer.buffer(payload.encode()), MqttQoS.AT_LEAST_ONCE, false, false)
                .onSuccess(packetId -> System.out.println("[MQTT] Cooler command published topic=" + topic
                        + " command=" + command
                        + " gradient=" + gradient
                        + " limit=" + maxGradient))
                .onSuccess(packetId -> gradientEventRepository.save(
                        homeId,
                        sensorId,
                        actuatorId,
                        gradient,
                        maxGradient,
                        command,
                        reason,
                        System.currentTimeMillis()
                ))
                .onFailure(err -> System.out.println("[MQTT] Cooler command publish failed topic=" + topic
                        + " error=" + err.getMessage()));
    }

    private String buildCoolerCommand(boolean shouldCool) {
        return shouldCool ? "ON" : "OFF";
    }

    private String buildCoolerReason(boolean shouldCool) {
        return shouldCool ? "GRADIENT_LIMIT_EXCEEDED" : "GRADIENT_NORMAL";
    }

    private io.vertx.core.Future<io.vertx.core.http.HttpServer> setupHttpServer() {
        Router router = Router.router(vertx);
        router.route().handler(BodyHandler.create());

        router.get("/api/v1/health")
                .handler(this::handleHealth);

        router.get("/api/v1/homes/:homeId/winecellar/stability")
                .handler(this::handleGetWineCellarStability);

        router.put("/api/v1/homes/:homeId/winecellar/gradient_limit")
                .handler(this::handleUpdateGradientLimit);

        router.get("/api/v1/homes/:homeId/winecellar/readings")
                .handler(this::handleGetWineCellarReadings);

        router.get("/api/v1/homes/:homeId/winecellar/events")
                .handler(this::handleGetWineCellarEvents);

        router.get("/api/telemetry").handler(ctx -> {
            ctx.response()
                    .putHeader("content-type", "application/json")
                    .end(JsonObject.mapFrom(telemetryData).encodePrettily());
        });

        router.post("/api/telemetry").handler(ctx -> {
            try {
                JsonObject payload = ctx.body().asJsonObject();
                String deviceId = payload.getString("device_id");

                telemetryData.put(deviceId, payload);
                System.out.println("📥 REST POST interceptado [" + deviceId + "]: Value = " + payload.getDouble("value"));

                // Finalizar la petición HTTP para liberar la conexión del ESP32
                ctx.response().setStatusCode(201).end(new JsonObject().put("status", "accepted").encode());

                // Disparo asíncrono diferido de actuación electromecánica
                System.out.println("⏳ (Retardo 15s) Armando instrucción MQTT para actuador...");

                vertx.setTimer(15000, timerId -> {
                    if (mqttClient.isConnected()) {
                        String targetTopic = "devices/relay1/command";
                        JsonObject commandON = new JsonObject().put("state", "ON");

                        mqttClient.publish(targetTopic, Buffer.buffer(commandON.encode()), MqttQoS.AT_LEAST_ONCE, false, false);
                        System.out.println("📤 Señal de actuación ON despachada.");

                        // Retorno asíncrono a estado de reposo tras 5 segundos
                        vertx.setTimer(5000, offTimerId -> {
                            mqttClient.publish(targetTopic, Buffer.buffer(new JsonObject().put("state", "OFF").encode()), MqttQoS.AT_LEAST_ONCE, false, false);
                            System.out.println("📤 Señal de actuación OFF despachada.");
                        });
                    }
                });
            } catch (Exception e) {
                ctx.response().setStatusCode(400).end(new JsonObject().put("error", "Error de serialización entrante").encode());
            }
        });

        // Endpoint GET con filtro mediante Query Parameters: por ejemplo /api/telemetry/filter?minValue=25.0
        router.get("/api/telemetry/filter").handler(ctx -> {
            // 1. Extracción y validación del parámetro de consulta
            java.util.List<String> minValueParams = ctx.queryParam("minValue");

            if (minValueParams.isEmpty()) {
                ctx.response()
                        .setStatusCode(400)
                        .putHeader("content-type", "application/json")
                        .end(new JsonObject().put("error", "Falta el parámetro obligatorio 'minValue'").encode());
                return;
            }

            try {
                // 2. Conversión estricta de tipo
                double minValue = Double.parseDouble(minValueParams.get(0));
                io.vertx.core.json.JsonArray filteredResults = new io.vertx.core.json.JsonArray();

                // 3. Filtrado iterativo sobre la estructura de datos en memoria
                for (JsonObject telemetry : telemetryData.values()) {
                    if (telemetry.containsKey("value") && telemetry.getDouble("value") >= minValue) {
                        filteredResults.add(telemetry);
                    }
                }

                // 4. Retorno del subconjunto de datos
                ctx.response()
                        .setStatusCode(200)
                        .putHeader("content-type", "application/json")
                        .end(filteredResults.encodePrettily());

            } catch (NumberFormatException e) {
                // Intercepción de fallos de parseo si el cliente envía cadenas alfanuméricas
                ctx.response()
                        .setStatusCode(400)
                        .putHeader("content-type", "application/json")
                        .end(new JsonObject().put("error", "Formato numérico inválido para 'minValue'").encode());
            }
        });

        return vertx.createHttpServer().requestHandler(router).listen(8080);
    }

    private void handleGetWineCellarStability(RoutingContext ctx) {
        String homeId = ctx.pathParam("homeId");
        JsonObject status = wineCellarService.getStabilityStatus(homeId);

        System.out.println("[REST] Stability requested homeId=" + homeId);
        ctx.response()
                .setStatusCode(200)
                .putHeader("content-type", "application/json")
                .end(status.encodePrettily());
    }

    private void handleHealth(RoutingContext ctx) {
        boolean databaseConnected = isDatabaseConnected();
        JsonObject response = new JsonObject()
                .put("status", mqttConnected && databaseConnected ? "UP" : "DEGRADED")
                .put("mqtt", mqttConnected ? "CONNECTED" : "DISCONNECTED")
                .put("database", databaseConnected ? "CONNECTED" : "DISCONNECTED")
                .put("timestamp", System.currentTimeMillis());

        ctx.response()
                .setStatusCode(200)
                .putHeader("content-type", "application/json")
                .end(response.encodePrettily());
    }

    private void handleUpdateGradientLimit(RoutingContext ctx) {
        String homeId = ctx.pathParam("homeId");
        JsonObject body;

        try {
            body = ctx.body().asJsonObject();
        } catch (Exception e) {
            sendBadRequest(ctx, "Invalid JSON body");
            return;
        }

        if (body == null || !body.containsKey("max_gradient")) {
            sendBadRequest(ctx, "Field max_gradient is required");
            return;
        }

        Object maxGradientValue = body.getValue("max_gradient");
        if (!(maxGradientValue instanceof Number)) {
            sendBadRequest(ctx, "Field max_gradient must be numeric");
            return;
        }

        double maxGradient = ((Number) maxGradientValue).doubleValue();
        if (maxGradient <= 0) {
            sendBadRequest(ctx, "max_gradient must be greater than 0");
            return;
        }

        try {
            gradientLimitRepository.upsert(homeId, maxGradient);
        } catch (SQLException e) {
            System.err.println("[DB] Error saving gradient limit homeId=" + homeId + ": " + e.getMessage());
            sendInternalServerError(ctx, "Could not persist gradient limit");
            return;
        }

        wineCellarService.setGradientLimit(homeId, maxGradient);
        System.out.println("[REST] Gradient limit updated homeId=" + homeId + " maxGradient=" + maxGradient);

        ctx.response()
                .setStatusCode(200)
                .putHeader("content-type", "application/json")
                .end(new JsonObject()
                        .put("homeId", homeId)
                        .put("max_gradient", maxGradient)
                        .put("message", "Gradient limit updated")
                        .encodePrettily());
    }

    private void handleGetWineCellarReadings(RoutingContext ctx) {
        String homeId = ctx.pathParam("homeId");
        System.out.println("[REST] Readings history requested homeId=" + homeId);

        ctx.response()
                .setStatusCode(200)
                .putHeader("content-type", "application/json")
                .end(new JsonObject()
                        .put("homeId", homeId)
                        .put("readings", sensorReadingRepository.findByHomeId(homeId))
                        .encodePrettily());
    }

    private void handleGetWineCellarEvents(RoutingContext ctx) {
        String homeId = ctx.pathParam("homeId");
        System.out.println("[REST] Gradient events history requested homeId=" + homeId);

        ctx.response()
                .setStatusCode(200)
                .putHeader("content-type", "application/json")
                .end(new JsonObject()
                        .put("homeId", homeId)
                        .put("events", gradientEventRepository.findByHomeId(homeId))
                        .encodePrettily());
    }

    private void sendBadRequest(RoutingContext ctx, String message) {
        ctx.response()
                .setStatusCode(400)
                .putHeader("content-type", "application/json")
                .end(new JsonObject().put("error", message).encode());
    }

    private void sendInternalServerError(RoutingContext ctx, String message) {
        ctx.response()
                .setStatusCode(500)
                .putHeader("content-type", "application/json")
                .end(new JsonObject().put("error", message).encode());
    }

    private boolean isDatabaseConnected() {
        try (Connection ignored = DatabaseManager.getConnection()) {
            return true;
        } catch (SQLException e) {
            System.err.println("[DB] Health check failed: " + e.getMessage());
            return false;
        }
    }
}
