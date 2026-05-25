# Guia De Demo

Guion recomendado para presentar el proyecto en clase.

## 1. Arquitectura General

Explica el flujo:

```text
DHT11 -> ESP32 sensor -> MQTT ambient -> backend Vert.x -> SQLite
                                           |
                                           v
                                     MQTT command -> ESP32 actuador -> rele
```

El backend separa viviendas usando `homeId`, sensores usando `sensorId` y actuadores usando `actuatorId`.

## 2. Arrancar Mosquitto

```powershell
cd "C:\Program Files (x86)\Mosquitto"
mosquitto.exe -c "RUTA_DEL_PROYECTO\tools\mosquitto\mosquitto.conf" -v
```

## 3. Arrancar Backend

```powershell
cd backend
mvn clean package
mvn exec:java
```

Debe verse que HTTP arranca en `8080`, MQTT conecta a `localhost:1883` y SQLite se inicializa.

## 4. Abrir MQTT Explorer O mosquitto_sub

Para escuchar comandos del actuador:

```powershell
cd "C:\Program Files (x86)\Mosquitto"
mosquitto_sub -h localhost -t home/home01/winecellar/cooler01/command
```

Para escuchar lecturas del sensor:

```powershell
mosquitto_sub -h localhost -t home/home01/winecellar/temp01/ambient
```

## 5. Encender ESP32 Sensor

Sube el firmware si hace falta:

```powershell
cd firmware/esp32-sensor
pio run --target upload
pio device monitor
```

El monitor serie debe mostrar WiFi, MQTT y publicaciones periodicas.

## 6. Ver Lecturas Llegando Por MQTT

Si no hay hardware, simula una lectura:

```powershell
mosquitto_pub -h localhost -t home/home01/winecellar/temp01/ambient -m "{\"temperature\":20.0,\"humidity\":65.0}"
```

## 7. Encender ESP32 Actuador

```powershell
cd firmware/esp32-actuator
pio run --target upload
pio device monitor
```

Debe suscribirse a:

```text
home/home01/winecellar/cooler01/command
```

## 8. Provocar Subida Termica O Simularla

Para pruebas reales, calienta suavemente el DHT11. Para prueba simulada:

```powershell
mosquitto_pub -h localhost -t home/home01/winecellar/temp01/ambient -m "{\"temperature\":20.0,\"humidity\":65.0}"
```

Espera al menos `30` segundos por la ventana minima de calculo y envia:

```powershell
mosquitto_pub -h localhost -t home/home01/winecellar/temp01/ambient -m "{\"temperature\":20.5,\"humidity\":65.0}"
```

## 9. Ver Calculo De Gradiente

El backend debe mostrar un log con:

```text
gradient
maxGradient
recoveryGradient
previousState
newState
stateChanged
```

## 10. Ver Publicacion ON/OFF

Cuando `gradient > maxGradient`, el backend publica:

```json
{"command":"ON","reason":"GRADIENT_LIMIT_EXCEEDED"}
```

Cuando el cooler esta encendido y `gradient < recoveryGradient`, publica:

```json
{"command":"OFF","reason":"GRADIENT_NORMAL"}
```

## 11. Ver Rele Activandose

El monitor serie del actuador debe mostrar:

```text
[RELAY] ON
[RELAY] OFF
```

## 12. Consultar REST /stability

```powershell
curl http://localhost:8080/api/v1/homes/home01/winecellar/stability
```

## 13. Cambiar max_gradient Por REST

```powershell
curl -X PUT http://localhost:8080/api/v1/homes/home01/winecellar/gradient_limit -H "Content-Type: application/json" -d "{\"max_gradient\":2.0}"
```

## 14. Demostrar Multi-Tenancy

Configura limites distintos:

```powershell
curl -X PUT http://localhost:8080/api/v1/homes/home01/winecellar/gradient_limit -H "Content-Type: application/json" -d "{\"max_gradient\":1.5}"
curl -X PUT http://localhost:8080/api/v1/homes/home02/winecellar/gradient_limit -H "Content-Type: application/json" -d "{\"max_gradient\":3.0}"
```

Envia dato de `home02`:

```powershell
mosquitto_pub -h localhost -t home/home02/winecellar/temp01/ambient -m "{\"temperature\":18.0,\"humidity\":70.0}"
curl http://localhost:8080/api/v1/homes/home02/winecellar/stability
```

La respuesta debe mostrar solo datos de `home02`.

## 15. Mostrar SQLite

Consulta historicos:

```powershell
curl http://localhost:8080/api/v1/homes/home01/winecellar/readings
curl http://localhost:8080/api/v1/homes/home01/winecellar/events
```

El fichero de base de datos se crea como:

```text
backend/winecellar.db
```
