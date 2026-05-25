# Hardware

## ESP32 Sensor Con DHT11

Conexion recomendada:

```text
DHT11 VCC  -> ESP32 3V3
DHT11 DATA -> ESP32 GPIO4
DHT11 GND  -> ESP32 GND
```

Notas:

- En el codigo se usa `DHTPIN 4`, que significa `GPIO4`.
- No significa necesariamente pin fisico numero 4.
- En algunas placas puede aparecer como `IO4`, `G4` o `GPIO4`.
- Si el DHT11 es de 4 pines sin modulo, usa una resistencia pull-up de `10k` entre `VCC` y `DATA`.
- Si es un modulo de 3 pines, normalmente ya trae pull-up.

## ESP32 Actuador Con Rele

Conexion recomendada:

```text
Rele VCC -> ESP32 5V/VIN
Rele GND -> ESP32 GND
Rele IN  -> ESP32 GPIO26
```

Notas:

- En el codigo se usa `RELAY_PIN 26`, que significa `GPIO26`.
- Muchos modulos rele son activos en `LOW`.
- Por defecto se usa `RELAY_ON LOW` y `RELAY_OFF HIGH`.
- Si el rele funciona al reves, cambia a `RELAY_ON HIGH` y `RELAY_OFF LOW`.
- No uses 230V en la demo.
- Usa una carga segura: LED, ventilador pequeno de 5V, buzzer o similar.

## Configuracion De Red

Antes de subir firmware, cambia en cada `main.cpp`:

- `ssid`
- `password`
- `mqtt_server`

`mqtt_server` debe ser la IPv4 local del PC donde corre Mosquitto, no `localhost`.

En Windows:

```powershell
ipconfig
```

Busca `Direccion IPv4` en el adaptador WiFi.

Mosquitto debe aceptar conexiones LAN:

```text
listener 1883 0.0.0.0
allow_anonymous true
```

Si el ESP32 no conecta, abre el puerto TCP `1883` en el firewall de Windows.

## Comandos PlatformIO Sensor

```powershell
cd firmware/esp32-sensor
pio run
pio run --target upload
pio device monitor
```

## Comandos PlatformIO Actuador

```powershell
cd firmware/esp32-actuator
pio run
pio run --target upload
pio device monitor
```

Desde VSCode con PlatformIO tambien puedes usar `Build`, `Upload` y `Monitor`.

## Prueba Sensor

1. Arranca Mosquitto:

```powershell
cd "C:\Program Files (x86)\Mosquitto"
mosquitto.exe -c "RUTA_DEL_PROYECTO\tools\mosquitto\mosquitto.conf" -v
```

2. Arranca el backend:

```powershell
cd backend
mvn exec:java
```

3. Escucha lecturas:

```powershell
cd "C:\Program Files (x86)\Mosquitto"
mosquitto_sub -h localhost -t home/home01/winecellar/temp01/ambient
```

4. Sube y monitoriza el ESP32 sensor:

```powershell
cd firmware/esp32-sensor
pio run --target upload
pio device monitor
```

Payload esperado:

```json
{"temperature":22.40,"humidity":63.00}
```

## Prueba Actuador

1. Arranca Mosquitto.
2. Sube y monitoriza el ESP32 actuador.
3. Publica `ON`:

```powershell
cd "C:\Program Files (x86)\Mosquitto"
mosquitto_pub -h localhost -t home/home01/winecellar/cooler01/command -m "{\"command\":\"ON\",\"reason\":\"TEST\"}"
```

4. Publica `OFF`:

```powershell
mosquitto_pub -h localhost -t home/home01/winecellar/cooler01/command -m "{\"command\":\"OFF\",\"reason\":\"TEST\"}"
```

El monitor serie debe mostrar `[RELAY] ON` y `[RELAY] OFF`.

## Prueba De Integracion

```text
DHT11 -> ESP32 sensor -> MQTT ambient -> backend Vert.x -> calculo gradiente -> MQTT command -> ESP32 actuador -> rele
```

1. Arranca Mosquitto.
2. Arranca el backend.
3. Enciende el ESP32 sensor.
4. Enciende el ESP32 actuador.
5. Calienta suavemente el DHT11 con la mano o aire templado.
6. El backend debe detectar un gradiente alto y publicar `command=ON`.
7. El ESP32 actuador debe activar el rele.
8. Cuando el gradiente baje por debajo del umbral de recuperacion, el backend debe publicar `command=OFF`.
9. El ESP32 actuador debe apagar el rele.
