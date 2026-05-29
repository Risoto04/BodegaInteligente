# BodegaInteligente

Proyecto IoT de bodega inteligente con backend Java Vert.x, MQTT, SQLite y firmware para dos ESP32: un sensor DHT11 y un actuador con rele.

Desarrollado por Hugo Ruiz Risoto e Ismael Suárez Pérez

## Arquitectura

```text
DHT11 -> ESP32 sensor -> MQTT -> backend Vert.x -> SQLite
                                   |
                                   v
                             MQTT comando -> ESP32 actuador -> rele
```

El sistema es multi-tenant: `homeId` identifica cada vivienda o instalacion, y el backend separa lecturas, gradientes, limites y estado del enfriador por vivienda.

## Requisitos

- Java 17
- Maven
- Mosquitto
- PlatformIO
- ESP32 DevKit
- Sensor DHT11
- Modulo rele

## Estructura

- `backend/`: servidor Java Vert.x con Maven.
- `firmware/esp32-sensor/`: firmware PlatformIO del sensor DHT11.
- `firmware/esp32-actuator/`: firmware PlatformIO del actuador con rele.
- `docs/`: documentacion de API, MQTT, hardware, demo y pruebas.
- `tools/mosquitto/`: configuracion local de Mosquitto.

## Arrancar Mosquitto En Windows

```powershell
cd "C:\Program Files (x86)\Mosquitto"
mosquitto.exe -c "RUTA_DEL_PROYECTO\tools\mosquitto\mosquitto.conf" -v
```

La configuracion de demo esta en `tools/mosquitto/mosquitto.conf` y permite conexiones LAN sin usuario para desarrollo.

## Arrancar Backend

```powershell
cd backend
mvn clean package
mvn exec:java
```

Tambien puedes ejecutar `ServerLauncher` desde IntelliJ.

## Firmware Sensor

Antes de subirlo, cambia en `firmware/esp32-sensor/src/main.cpp`:

- `ssid`
- `password`
- `mqtt_server`

`mqtt_server` debe ser la IPv4 local del PC donde corre Mosquitto, no `localhost`.

```powershell
cd firmware/esp32-sensor
pio run
pio run --target upload
pio device monitor
```

O compilar manualmente en el editor (VSCode p.ej.) usando PlatformIO dentro de la carpeta específica y luego cargando el código en el micro

## Firmware Actuador

Antes de subirlo, cambia en `firmware/esp32-actuator/src/main.cpp`:

- `ssid`
- `password`
- `mqtt_server`

```powershell
cd firmware/esp32-actuator
pio run
pio run --target upload
pio device monitor
```
O compilar manualmente en el editor (VSCode p.ej.) usando PlatformIO dentro de la carpeta específica y luego cargando el código en el micro

## Probar MQTT

Enviar lectura simulada:

```powershell
cd "C:\Program Files (x86)\Mosquitto"
mosquitto_pub -h localhost -t home/home01/winecellar/temp01/ambient -m "{\"temperature\":20.0,\"humidity\":65.0}"
```

Escuchar comandos al actuador:

```powershell
mosquitto_sub -h localhost -t home/home01/winecellar/cooler01/command
```

## Probar REST

```powershell
curl http://localhost:8080/api/v1/health
curl http://localhost:8080/api/v1/homes/home01/winecellar/stability
curl -X PUT http://localhost:8080/api/v1/homes/home01/winecellar/gradient_limit -H "Content-Type: application/json" -d "{\"max_gradient\":2.0}"
curl http://localhost:8080/api/v1/homes/home01/winecellar/readings
curl http://localhost:8080/api/v1/homes/home01/winecellar/events
```

## Probar SQLite

Al arrancar el backend se crea `backend/winecellar.db`. Las tablas principales son:

- `sensor_readings`
- `gradient_events`
- `gradient_limits`

Puedes comprobar la persistencia consultando los endpoints historicos `readings` y `events`.

## Ejecutar Tests

```powershell
cd backend
mvn test
```

Los tests principales estan implementados en:

- `backend/src/test/java/es/us/dad/vertx/service/WineCellarServiceTest.java`

## Demostrar Multi-Tenancy

```powershell
curl -X PUT http://localhost:8080/api/v1/homes/home01/winecellar/gradient_limit -H "Content-Type: application/json" -d "{\"max_gradient\":1.5}"
curl -X PUT http://localhost:8080/api/v1/homes/home02/winecellar/gradient_limit -H "Content-Type: application/json" -d "{\"max_gradient\":3.0}"
mosquitto_pub -h localhost -t home/home02/winecellar/temp01/ambient -m "{\"temperature\":18.0,\"humidity\":70.0}"
curl http://localhost:8080/api/v1/homes/home02/winecellar/stability
```

`home01` y `home02` mantienen limites, lecturas y estados separados.

## Documentacion

- `docs/demo-guide.md`: guion de demo completo.
- `docs/api-rest.md`: endpoints REST.
- `docs/canales-mqtt.md`: canales y payloads MQTT.
- `docs/hardware.md`: cableado y red.
- `docs/curl-tests.md`: pruebas manuales.
- `docs/design-decisions.md`: decisiones tecnicas.

