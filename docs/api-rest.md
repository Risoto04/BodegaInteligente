# API REST

Base URL:

```text
http://localhost:8080
```

## Estado Del Sistema

```text
GET /api/v1/health
```

Comando:

```powershell
curl http://localhost:8080/api/v1/health
```

Respuesta esperada:

```json
{
  "status": "UP",
  "mqtt": "CONNECTED",
  "database": "CONNECTED",
  "timestamp": 1716650000000
}
```

Si MQTT o SQLite fallan, `status` puede aparecer como `DEGRADED`.

## Consultar Estabilidad

```text
GET /api/v1/homes/:homeId/winecellar/stability
```

Comando:

```powershell
curl http://localhost:8080/api/v1/homes/home01/winecellar/stability
```

Respuesta esperada:

```json
{
  "homeId": "home01",
  "maxGradient": 1.5,
  "recoveryGradient": 1.05,
  "coolingActive": true,
  "sensors": [
    {
      "sensorId": "temp01",
      "temperature": 22.5,
      "humidity": 65.0,
      "gradient": 2.4,
      "status": "UNSTABLE",
      "lastUpdate": 1716650000000
    }
  ]
}
```

Sin datos:

```json
{
  "homeId": "home01",
  "maxGradient": 1.5,
  "recoveryGradient": 1.05,
  "coolingActive": false,
  "sensors": [],
  "message": "No sensor data available for this home"
}
```

## Actualizar Limite De Gradiente

```text
PUT /api/v1/homes/:homeId/winecellar/gradient_limit
```

Comando:

```powershell
curl -X PUT http://localhost:8080/api/v1/homes/home01/winecellar/gradient_limit -H "Content-Type: application/json" -d "{\"max_gradient\":2.0}"
```

Payload valido:

```json
{
  "max_gradient": 2.0
}
```

Respuesta:

```json
{
  "homeId": "home01",
  "max_gradient": 2.0,
  "message": "Gradient limit updated"
}
```

Errores:

```json
{"error":"Field max_gradient is required"}
{"error":"Field max_gradient must be numeric"}
{"error":"max_gradient must be greater than 0"}
```

## Historico De Lecturas

```text
GET /api/v1/homes/:homeId/winecellar/readings
```

Comando:

```powershell
curl http://localhost:8080/api/v1/homes/home01/winecellar/readings
```

Respuesta:

```json
{
  "homeId": "home01",
  "readings": [
    {
      "sensorId": "temp01",
      "temperature": 22.4,
      "humidity": 65.0,
      "timestamp": 1716650000000
    }
  ]
}
```

## Historico De Eventos

```text
GET /api/v1/homes/:homeId/winecellar/events
```

Comando:

```powershell
curl http://localhost:8080/api/v1/homes/home01/winecellar/events
```

Respuesta:

```json
{
  "homeId": "home01",
  "events": [
    {
      "sensorId": "temp01",
      "actuatorId": "cooler01",
      "gradient": 2.4,
      "maxGradient": 1.5,
      "command": "ON",
      "reason": "GRADIENT_LIMIT_EXCEEDED",
      "timestamp": 1716650000000
    }
  ]
}
```

## Endpoints Antiguos

Se mantienen para compatibilidad:

```text
GET /api/telemetry
POST /api/telemetry
GET /api/telemetry/filter
```
