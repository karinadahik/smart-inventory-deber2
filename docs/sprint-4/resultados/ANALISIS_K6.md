# Sprint 4 — Analisis de rendimiento con k6

## Objetivo
Establecer una linea base de latencia, throughput
y errores del endpoint GET /api/v1/inventory.

## Entorno
- Aplicacion: Smart Inventory, Spring Boot.
- Entorno: GitHub Codespaces con Docker Compose.
- Herramienta: k6 ejecutado en Docker.
- Usuarios virtuales: 2.
- Duracion: 30 segundos.
- Pausa por iteracion: 2 segundos.
- Operacion: lectura autenticada de inventario.

## Resultados reales
| Indicador | Resultado |
|---|---|
| Solicitudes totales | 30 |
| Solicitudes HTTP 200 | 30 |
| Checks exitosos | 100 % |
| Errores HTTP | 0 % |
| Latencia promedio | 8.16 ms |
| Latencia p50 | 6.76 ms |
| Latencia p95 | 18.73 ms |
| Latencia maxima | 23.64 ms |
| Throughput | 0.995356 req/s |

## Umbrales del ensayo histórico
- p95 menor que 1000 ms: APROBADO.
- Errores menores que 1 %: APROBADO.
- Checks exitosos mayores que 99 %: APROBADO.

## Interpretacion
El sistema respondio correctamente a la carga ligera
evaluada. La latencia p95 se mantuvo por debajo del
umbral propuesto y no se registraron errores.

Este resultado es una linea base, no una prueba de
capacidad maxima ni una garantia de rendimiento
en produccion.

## Evidencias
- [Resultado JSON de la ejecución](k6-baseline.json)
- [Script de lectura](../../../scripts/k6/inventory-read.js)

## Medición pendiente de reservas

SAT-10 fija p95 < 200 ms para consultas y < 400 ms para reservas. El p95 histórico de GET fue 18,73 ms con 30 solicitudes. El comando de reserva sigue pendiente de medición.

1. Con autorización, usar una instancia aislada con una base descartable, lotes vigentes y stock suficiente para el número fijado de reservas. Registrar el SHA, el entorno y la configuración.
2. Usar la petición de [`perf/reserve.js`](../../../perf/reserve.js) como referencia. Empezar con un usuario virtual, 30 reservas de una unidad, una pausa entre operaciones y una clave de idempotencia nueva por solicitud. Ejecutar las consultas GET por separado.
3. Reportar p50, p95, throughput y conteo de respuestas. Calcular latencia por separado para GET 200 y reserva 201. Registrar 409, 429 y otros errores como resultados separados. Si no se completa la muestra de reservas exitosas, conservar el tamaño real y explicar la limitación.
