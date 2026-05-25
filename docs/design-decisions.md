# Decisiones Tecnicas

## 1. El timestamp Lo Asigna El Backend

El ESP32 sensor no envia `timestamp`. El backend usa `System.currentTimeMillis()` al recibir la lectura para tener una referencia temporal comun.

## 2. Payload Simple Del Sensor

El ESP32 sensor solo envia:

```json
{
  "temperature": 22.4,
  "humidity": 63.0
}
```

Asi el firmware queda simple y el backend controla el historico.

## 3. Estado Actual En Memoria

El backend mantiene en memoria:

- `lastReadings`
- `currentGradients`
- `coolerStates`
- `gradientLimits`

Esto permite reaccionar rapido ante nuevas lecturas MQTT.

## 4. SQLite Como Historico

SQLite guarda:

- todas las lecturas recibidas
- eventos de comandos ON/OFF
- limites de gradiente por vivienda

La memoria decide el estado actual; SQLite conserva persistencia e historico.

## 5. Clave Multi-Tenant De Sensores

Para lecturas y gradientes se usa:

```text
homeId:sensorId
```

Ejemplo:

```text
home01:temp01
```

Asi dos viviendas pueden tener sensores con el mismo `sensorId` sin mezclarse.

## 6. Limites Por homeId

Los limites de gradiente se guardan por `homeId`. `home01` y `home02` pueden usar valores distintos.

## 7. No Se Usa Math.abs

Solo interesa una subida brusca de temperatura:

```text
gradient > maxGradient
```

Si el gradiente es negativo, la temperatura baja y no debe activar el enfriador.

## 8. Histeresis

La histeresis evita comandos repetidos cerca del limite:

```text
ON  si gradient > maxGradient
OFF si gradient < recoveryGradient
```

Donde:

```text
recoveryGradient = maxGradient * 0.70
```

Si el cooler ya esta encendido y el gradiente queda entre `recoveryGradient` y `maxGradient`, se mantiene encendido.

## 9. Ventana Temporal Minima

Se usa:

```text
MIN_DELTA_MILLIS = 30_000
```

Si dos lecturas llegan con menos de 30 segundos de diferencia, no se calcula gradiente. Esto evita extrapolar ruido de pocos segundos a `C/h`.

Para una demo rapida se puede bajar temporalmente este valor.

## 10. Calculo Del Gradiente

```text
deltaHours = (timestamp_actual - timestamp_anterior) / 3600000.0
gradient = (temperatura_actual - temperatura_anterior) / deltaHours
```

Los valores se redondean a 2 decimales para evitar respuestas como `179.999999999997`.

## 11. Actuador Por Defecto

El actuador por defecto es:

```text
cooler01
```

El topic incluye `homeId`:

```text
home/{homeId}/winecellar/cooler01/command
```

## 12. Sensor Y Actuador Separados

El sensor y el actuador son ESP32 distintos. Esto hace la demo mas clara y refleja una arquitectura IoT real.

## 13. MQTT Desacopla El Sistema

MQTT desacopla:

- ESP32 sensor
- backend Vert.x
- ESP32 actuador

Cada componente solo necesita conocer los topics.

## 14. API REST De Control

La API REST permite:

- consultar estabilidad
- cambiar limites en caliente
- revisar historicos
- consultar salud del sistema
