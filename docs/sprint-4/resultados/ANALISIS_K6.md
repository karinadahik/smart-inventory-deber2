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

## Medición controlada de consultas y reservas

SAT-10 fija p95 < 200 ms para consultas y < 400 ms para reservas. El ensayo del 3 de diciembre de 2026 usó la rama local de cierre sobre `6161a9f4`, Java 21, PostgreSQL 16, RabbitMQ 3.13 y k6 0.54.0. Los servicios se ejecutaron en una red descartable con la semilla V9000.

| Operación | Respuestas exitosas | p50 | p95 | Objetivo |
|---|---:|---:|---:|---:|
| Consulta HTTP 200 | 30/30 | 5,32 ms | 7,63 ms | < 200 ms |
| Reserva HTTP 201 | 30/30 | 8,87 ms | 31,56 ms | < 400 ms |

Cada fase usó un usuario virtual, 30 iteraciones y pausa de 200 ms. La fase de reservas comenzó a los 21 segundos y cada comando reservó una unidad con una clave nueva. El total fue de 60 peticiones, 0 fallos y 2,18 solicitudes/s sobre la duración total, incluida la espera entre fases. Los datos describen una carga ligera local. [Reporte original de k6](k6-sat10-laboratorio.json)

SHA-256 del JAR medido: `957d88f2dfd24c2e537159bc77f203b4c42432f6df6609ef219a48d6b36219be`. El ensayo se hizo antes de habilitar las observaciones AMQP en la última compilación local.

## Repetición sobre el candidato final

El 3 de diciembre de 2026, `scripts/verify-release-lab.ps1 -Image smart-inventory-final-lab:verified` ejecutó k6 0.54.0 en la red aislada después del rollback a la imagen `sha256:3efc9e75e2a2153b878ab3830795d7c0f6e1eb438d849fcbba7e81f588e7f589`. Se usó V9000 y 1 usuario virtual activo por fase.

| Operación | Solicitudes | p50 | p95 | Objetivo p95 |
|---|---:|---:|---:|---:|
| GET inventario | 30 HTTP 200 | 9,45 ms | 11,89 ms | < 200 ms |
| POST reservas | 30 HTTP 201 | 21,31 ms | 37,92 ms | < 400 ms |

Duración total 27,8 s, incluyendo la espera entre fases. Throughput global 2,16 solicitudes/s. Cero respuestas 409, 429 u otros errores durante la carga. SAT tuvo verificaciones separadas de 409. El muestreo de throttling y las pruebas de los limitadores se registran aparte. [JSON final de k6](candidato-final/k6.json) · [Consola](candidato-final/k6-console.txt)

Para repetirlo, preparar un laboratorio nuevo y ejecutar [`perf/reserve.js`](../../../perf/reserve.js) con `BASE_URL`, un `RUN_ID` único y `DISPOSABLE_LAB=yes`. El script solo incorpora HTTP 200 y 201 a las latencias correspondientes. Cualquier otro código incumple la comprobación de éxito de esa operación.
