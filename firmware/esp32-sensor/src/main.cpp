#include <Arduino.h>
#include <DHT.h>
#include <PubSubClient.h>
#include <WiFi.h>

#define DHTPIN 4
#define DHTTYPE DHT11

const char* ssid = "YOUR_WIFI_SSID";
const char* password = "YOUR_WIFI_PASSWORD";
const char* mqtt_server = "IP_ADDRESS_OF_YOUR_MQTT_BROKER";
const int mqtt_port = 1883;

const char* homeId = "home01";
const char* sensorId = "temp01";

const unsigned long publishInterval = 5000;

WiFiClient espClient;
PubSubClient client(espClient);
DHT dht(DHTPIN, DHTTYPE);

unsigned long lastPublish = 0;

String buildSensorTopic() {
    return String("home/") + homeId + "/winecellar/" + sensorId + "/ambient";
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

void reconnectMqtt() {
    while (!client.connected()) {
        String clientId = String("ESP32Sensor-") + homeId + "-" + sensorId;
        Serial.print("[MQTT] Connecting as ");
        Serial.println(clientId);

        if (client.connect(clientId.c_str())) {
            Serial.println("[MQTT] Connected");
        } else {
            Serial.print("[MQTT] Failed rc=");
            Serial.print(client.state());
            Serial.println(" retrying in 5 seconds");
            delay(5000);
        }
    }
}

void publishReading() {
    if (!client.connected()) {
        Serial.println("[MQTT] Not connected, skipping publish");
        return;
    }

    float humidity = dht.readHumidity();
    float temperature = dht.readTemperature();

    if (isnan(temperature) || isnan(humidity)) {
        Serial.println("[SENSOR] Failed to read from DHT11");
        return;
    }

    char payload[128];
    snprintf(
            payload,
            sizeof(payload),
            "{\"temperature\":%.2f,\"humidity\":%.2f}",
            temperature,
            humidity
    );

    String topic = buildSensorTopic();

    Serial.print("[SENSOR] temperature=");
    Serial.print(temperature, 2);
    Serial.print(" humidity=");
    Serial.println(humidity, 2);

    Serial.print("[MQTT] Publishing topic=");
    Serial.print(topic);
    Serial.print(" payload=");
    Serial.println(payload);

    bool published = client.publish(topic.c_str(), payload);
    Serial.println(published ? "[MQTT] Publish OK" : "[MQTT] Publish FAILED");
}

void setup() {
    Serial.begin(115200);
    delay(1000);
    dht.begin();
    setupWifi();

    client.setServer(mqtt_server, mqtt_port);
}

void loop() {
    ensureWifiConnected();

    if (!client.connected()) {
        reconnectMqtt();
    }

    client.loop();

    unsigned long now = millis();
    if (now - lastPublish >= publishInterval) {
        lastPublish = now;
        publishReading();
    }
}
