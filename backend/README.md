# Backend Vert.x

Backend Java para la bodega inteligente multi-tenant.

## Que Hace

- Arranca HTTP en `8080`.
- Conecta por MQTT a Mosquitto en `localhost:1883`.
- Escucha lecturas en `home/+/winecellar/+/ambient`.
- Calcula el gradiente termico en `C/h`.
- Usa histeresis para evitar encendidos y apagados repetidos.
- Publica comandos `ON` y `OFF` al actuador `cooler01`.
- Expone endpoints REST de estabilidad, limite, salud e historicos.
- Persiste lecturas, eventos y limites en SQLite.

## Clases Principales

- `SensorApiVerticle`: configura HTTP, MQTT, REST y repositorios.
- `WineCellarReading`: modelo de lectura de temperatura y humedad.
- `WineCellarProcessingResult`: resultado de procesar una lectura.
- `WineCellarService`: estado en memoria, gradiente, histeresis y multi-tenancy.
- `DatabaseManager`: conexion SQLite y creacion de tablas.
- `SensorReadingRepository`: historico de lecturas.
- `GradientEventRepository`: historico de comandos ON/OFF.
- `GradientLimitRepository`: limites por vivienda.

## MQTT

Sensor:

```text
home/{homeId}/winecellar/{sensorId}/ambient
```

Actuador:

```text
home/{homeId}/winecellar/cooler01/command
```

## REST

```text
GET /api/v1/health
GET /api/v1/homes/{homeId}/winecellar/stability
PUT /api/v1/homes/{homeId}/winecellar/gradient_limit
GET /api/v1/homes/{homeId}/winecellar/readings
GET /api/v1/homes/{homeId}/winecellar/events
```

Los endpoints antiguos de telemetry siguen disponibles:

```text
GET /api/telemetry
POST /api/telemetry
GET /api/telemetry/filter
```

## Calculo Del Gradiente

```text
deltaHours = (timestamp_actual - timestamp_anterior) / 3600000.0
gradient = (temperatura_actual - temperatura_anterior) / deltaHours
```

No se usa `Math.abs(gradient)`: solo interesa una subida rapida de temperatura.

La histeresis funciona asi:

- `ON` si `gradient > maxGradient`.
- `OFF` solo si `gradient < maxGradient * 0.70`.
- Entre esos dos valores se mantiene el estado anterior.

Tambien existe una ventana minima de `30` segundos entre lecturas para evitar extrapolar ruido a `C/h`.

## Ejecutar

```powershell
cd backend
mvn clean package
mvn exec:java
```

## Tests

```powershell
cd backend
mvn test
```
