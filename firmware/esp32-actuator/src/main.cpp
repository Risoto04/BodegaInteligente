#include <Arduino.h>
#include <ArduinoJson.h>
#include <PubSubClient.h>
#include <WiFi.h>

#define RELAY_PIN 26
#define RELAY_ON LOW
#define RELAY_OFF HIGH

const char* ssid = "YOUR_WIFI_SSID";
const char* password = "YOUR_WIFI_PASSWORD";
const char* mqtt_server = "IP_ADDRESS_OF_YOUR_MQTT_BROKER";
const int mqtt_port = 1883;

const char* homeId = "home01";
const char* actuatorId = "cooler01";

WiFiClient espClient;
PubSubClient client(espClient);

bool relayState = false;

String buildCommandTopic() {
    return String("home/") + homeId + "/winecellar/" + actuatorId + "/command";
}

void setupWifi() {
    Serial.print("[WIFI] Connecting to ");
    Serial.println(ssid);

    WiFi.mode(WIFI_STA);
    WiFi.begin(ssid, password);

    while (WiFi.status() != WL_CONNECTED) {
        delay(500);
        Serial.print(".");
    }

    Serial.println();
    Serial.println("[WIFI] Connected");
    Serial.print("[WIFI] ESP32 IP: ");
    Serial.println(WiFi.localIP());
}

void ensureWifiConnected() {
    if (WiFi.status() == WL_CONNECTED) {
        return;
    }

    Serial.println("[WIFI] Connection lost, reconnecting");
    setupWifi();
}

void setRelay(bool enabled) {
    relayState = enabled;
    digitalWrite(RELAY_PIN, enabled ? RELAY_ON : RELAY_OFF);
    Serial.println(enabled ? "[RELAY] ON" : "[RELAY] OFF");
}

void mqttCallback(char* topic, byte* payload, unsigned int length) {
    char buffer[256];
    unsigned int copyLength = min(length, sizeof(buffer) - 1);
    memcpy(buffer, payload, copyLength);
    buffer[copyLength] = '\0';

    Serial.print("[MQTT] Message received topic=");
    Serial.print(topic);
    Serial.print(" payload=");
    Serial.println(buffer);

    StaticJsonDocument<256> doc;
    DeserializationError error = deserializeJson(doc, buffer);
    if (error) {
        Serial.println("[MQTT] Invalid JSON payload");
        return;
    }

    const char* command = doc["command"];
    if (command == nullptr) {
        Serial.println("[MQTT] Missing command field");
        return;
    }

    if (doc.containsKey("reason")) {
        Serial.print("[MQTT] reason=");
        Serial.println(doc["reason"].as<const char*>());
    }

    if (doc.containsKey("gradient")) {
        Serial.print("[MQTT] gradient=");
        Serial.println(doc["gradient"].as<double>());
    }

    if (doc.containsKey("max_gradient")) {
        Serial.print("[MQTT] max_gradient=");
        Serial.println(doc["max_gradient"].as<double>());
    }

    if (strcmp(command, "ON") == 0) {
        setRelay(true);
    } else if (strcmp(command, "OFF") == 0) {
        setRelay(false);
    } else {
        Serial.print("[MQTT] Unknown command: ");
        Serial.println(command);
    }
}

void reconnectMqtt() {
    while (!client.connected()) {
        String clientId = String("ESP32Actuator-") + homeId + "-" + actuatorId;
        Serial.print("[MQTT] Connecting as ");
        Serial.println(clientId);

        if (client.connect(clientId.c_str())) {
            Serial.println("[MQTT] Connected");
            String topic = buildCommandTopic();
            client.subscribe(topic.c_str());
            Serial.print("[MQTT] Subscribed to ");
            Serial.println(topic);
        } else {
            Serial.print("[MQTT] Failed rc=");
            Serial.print(client.state());
            Serial.println(" retrying in 5 seconds");
            delay(5000);
        }
    }
}

void setup() {
    Serial.begin(115200);
    delay(1000);
    pinMode(RELAY_PIN, OUTPUT);
    setRelay(false);

    setupWifi();
    client.setServer(mqtt_server, mqtt_port);
    client.setCallback(mqttCallback);
}

void loop() {
    ensureWifiConnected();

    if (!client.connected()) {
        reconnectMqtt();
    }

    client.loop();
}
