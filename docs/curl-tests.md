# Pruebas Manuales Con curl Y Mosquitto

Antes de empezar, arranca Mosquitto y el backend.

Si `mosquitto_pub` o `mosquitto_sub` no estan en el `PATH`, ejecuta los comandos MQTT desde:

```powershell
cd "C:\Program Files (x86)\Mosquitto"
```

## 1. Consultar Estabilidad Sin Datos

```powershell
curl http://localhost:8080/api/v1/homes/home01/winecellar/stability
```

Debe devolver `sensors: []`.

## 2. Configurar Limite De Gradiente

```powershell
curl -X PUT http://localhost:8080/api/v1/homes/home01/winecellar/gradient_limit -H "Content-Type: application/json" -d "{\"max_gradient\":2.0}"
```

## 3. Enviar Primera Lectura MQTT Simulada

```powershell
mosquitto_pub -h localhost -t home/home01/winecellar/temp01/ambient -m "{\"temperature\":20.0,\"humidity\":65.0}"
```

Debe guardarse como primera lectura, sin calcular gradiente.

## 4. Enviar Segunda Lectura MQTT Simulada

Espera al menos `30` segundos por la ventana minima:

```powershell
mosquitto_pub -h localhost -t home/home01/winecellar/temp01/ambient -m "{\"temperature\":20.5,\"humidity\":65.0}"
```

Si quieres una demo rapida, puedes bajar temporalmente `MIN_DELTA_MILLIS` en `WineCellarService`.

## 5. Consultar Estabilidad Con Datos

```powershell
curl http://localhost:8080/api/v1/homes/home01/winecellar/stability
```

Debe mostrar sensor, temperatura, humedad, gradiente y estado.

## 6. Consultar Historicos

```powershell
curl http://localhost:8080/api/v1/homes/home01/winecellar/readings
curl http://localhost:8080/api/v1/homes/home01/winecellar/events
```

## 7. Probar Payload REST Invalido

Falta `max_gradient`:

```powershell
curl -X PUT http://localhost:8080/api/v1/homes/home01/winecellar/gradient_limit -H "Content-Type: application/json" -d "{\"limit\":2.0}"
```

No numerico:

```powershell
curl -X PUT http://localhost:8080/api/v1/homes/home01/winecellar/gradient_limit -H "Content-Type: application/json" -d "{\"max_gradient\":\"alto\"}"
```

Menor o igual que cero:

```powershell
curl -X PUT http://localhost:8080/api/v1/homes/home01/winecellar/gradient_limit -H "Content-Type: application/json" -d "{\"max_gradient\":-1.0}"
```

## 8. Probar Multi-Tenancy Con home01 Y home02

```powershell
curl -X PUT http://localhost:8080/api/v1/homes/home01/winecellar/gradient_limit -H "Content-Type: application/json" -d "{\"max_gradient\":1.5}"
curl -X PUT http://localhost:8080/api/v1/homes/home02/winecellar/gradient_limit -H "Content-Type: application/json" -d "{\"max_gradient\":3.0}"
```

Envia lectura para `home02`:

```powershell
mosquitto_pub -h localhost -t home/home02/winecellar/temp01/ambient -m "{\"temperature\":18.0,\"humidity\":70.0}"
```

Consulta solo `home02`:

```powershell
curl http://localhost:8080/api/v1/homes/home02/winecellar/stability
```

## 9. Comprobar Limites Diferentes

```powershell
curl http://localhost:8080/api/v1/homes/home01/winecellar/stability
curl http://localhost:8080/api/v1/homes/home02/winecellar/stability
```

`home01` debe mantener `maxGradient` distinto de `home02`.

## 10. Salud Del Sistema

```powershell
curl http://localhost:8080/api/v1/health
```

Debe indicar HTTP activo, estado MQTT y estado SQLite.
