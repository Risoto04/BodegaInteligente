# Canales MQTT

## Canales Del Sensor

```text
home/{homeId}/winecellar/{sensorId}/ambient
```

Ejemplo:

```text
home/home01/winecellar/temp01/ambient
```

Payload:

```json
{
  "temperature": 22.4,
  "humidity": 63.0
}
```

El sensor solo envia `temperature` y `humidity`. El backend asigna el `timestamp` cuando recibe el mensaje.

## Canales De Comandos Del Actuador

```text
home/{homeId}/winecellar/{actuatorId}/command
```

Ejemplo:

```text
home/home01/winecellar/cooler01/command
```

Payload `ON`:

```json
{
  "command": "ON",
  "reason": "GRADIENT_LIMIT_EXCEEDED",
  "gradient": 2.4,
  "max_gradient": 1.5
}
```

Payload `OFF`:

```json
{
  "command": "OFF",
  "reason": "GRADIENT_NORMAL",
  "gradient": 0.4,
  "max_gradient": 1.5
}
```

## Multi-Tenancy

- `homeId` identifica la vivienda o instalacion.
- `sensorId` identifica el sensor concreto.
- `actuatorId` identifica el actuador concreto.
- El backend mantiene estados separados por `homeId` y `sensorId`.
- El topic del actuador incluye `homeId`, asi no se mezclan viviendas.
