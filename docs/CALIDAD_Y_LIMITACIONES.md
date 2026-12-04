# Cobertura de calidad y límites explícitos del laboratorio

Este documento identifica criterios de la consigna que **no quedan demostrados plenamente** solo con un pipeline en verde.

## Alcance del acceso y del dashboard

La API trabaja sobre un inventario compartido en el laboratorio. Las lecturas y las aprobaciones se autorizan por alcance. La prueba HTTP cubre 401, 403 y que dos clientes con permiso de reserva puedan usar la misma clave de idempotencia sin obtener la reserva del otro. El modelo carece de recursos de propiedad por cliente y de aislamiento entre organizaciones. Se comprobaron restricciones de parámetros, respuestas de validación sin diagnósticos internos y las cabeceras `nosniff` y `same-origin`. No se ejecutó un escaneo activo.

El dashboard distingue `lastStatus`, que pertenece a la reserva, de `inventoryFulfillmentMilestone`, que informa si consta el hito de stock reservado para el destino registrado. No hay estado de envío ni entidad de pedido independiente. `dataAgeMs` mide cuánto tiempo ha pasado desde `lastUpdatedAt`; `processingDelayMs` mide cuánto tardó en procesarse el evento.

| Aspecto | Evidencia existente | Limitación o acción pendiente |
|---|---|---|
| Lint / formato | Checkstyle en CI: tabulaciones, salto final de línea e imports comodín | Reglas básicas; no equivalen a un formateador integral |
| Cobertura | Medición histórica de JaCoCo: 23,55 % de líneas y 21,26 % de ramas con 23 pruebas de Surefire | La medición histórica excluye Failsafe y corresponde al corte anterior a esta rama |
| Protección de `main` | PR #8 y #9 y sus checks | Una rama fusionada y CI verde no prueban que `main` tenga reglas obligatorias de aprobación/branch protection configuradas |
| Alertas del pipeline | GitHub Actions muestra estados de jobs | No se identificó una notificación/alerta automatizada de fallos de CI a un canal de guardia |
| Circuit breaker | No se identificó en el código inspeccionado | No se ha demostrado una dependencia externa síncrona que obligue a introducirlo; justificar su omisión y reevaluar si cambia el diseño |
| Reintentos con jitter | Política exponencial aleatorizada en `RabbitConfig`, hasta tres intentos configurados. `MessagingFlowIT` indujo un fallo de escritura de PostgreSQL y verificó la recuperación | La prueba comprueba el reintento y su efecto. Los tiempos individuales del jitter no se usan como aserción |
| Recuperación real del broker/DLQ | [SAT-9 histórico](sprint-4/resultados/SAT9_ejecucion.txt) y `MessagingFlowIT` con RabbitMQ y PostgreSQL descartables | La prueba de DLQ acredita el mensaje rechazado y sus cabeceras `x-death`. El ensayo posterior verificó reprocesamiento y entrega de la alerta a un receptor local. [Resultados](sprint-4/resultados/cierre-tecnico/RESUMEN.md) |
| Rollback persistente | [Ensayo de defensa](DEMO_FINAL_10_12_MIN.md#resultado-observado-del-ensayo-del-4-de-diciembre-de-2026) | La recuperación conservó PostgreSQL y los saldos en el entorno de laboratorio |
| Demo final | [`DEMO_FINAL_10_12_MIN.md`](DEMO_FINAL_10_12_MIN.md) | Guion disponible; no hay video ni confirmación de presentación en vivo |

**Criterio de rigor:** en la defensa distinguir funcionalidad implementada, prueba automatizada, resultado observado y capacidad que aún carece de validación. Si el profesor pide evidencia extra, añadirla después de ejecutar realmente las pruebas.

## Alcance real de las pruebas

- Unitarias: FEFO, punto de reposición y comparación de
  algoritmos de rate limiting.
- Regresión HTTP: respuestas de error 404, 405 y 415.
- Contrato: validación de respuestas HTTP de inventario, de tres tipos de eventos publicados y comparación conservadora del OpenAPI con el corte v1 de referencia.
- Integración: PostgreSQL y RabbitMQ reales con Testcontainers. Incluye rechazo sin ruta, confirmación de entrega tras crear el binding, redelivery de un evento, recuperación de un fallo transitorio y entrada en DLQ.
- SAT-9: recuperación de RabbitMQ verificada por ejecución
  manual posterior, con evidencia registrada.
- SAT-10: [prueba local de carga ligera](sprint-4/resultados/ANALISIS_K6.md#medición-controlada-de-consultas-y-reservas) con 30 consultas y 30 reservas exitosas.

La verificación posterior del 3 de diciembre de 2026 concluyó con **26 pruebas de Surefire y 12 de Failsafe**, sin fallos ni omisiones, y cero infracciones de Checkstyle. [Extracto de Maven](sprint-4/resultados/verificacion-resiliencia-local.txt)

- PostgreSQL pausado por Docker: la reserva HTTP devolvió 503 y `Retry-After: 5`. Tras reanudar la base se comprobó que el intento no había creado una reserva ni consumido su clave.
- RabbitMQ detenido mediante `rabbitmqctl stop_app` dentro del contenedor de prueba: la reserva y el Outbox se confirmaron en PostgreSQL. Al reiniciar RabbitMQ, el consumidor actualizó el dashboard y quedaron una reserva y dos unidades reservadas.
- DLQ: el fallo persistente produjo tres intentos de escritura. El test inspeccionó `x-death`, corrigió la causa y confirmó el enrutamiento antes de hacer ack. Un segundo envío del mismo `eventId` quedó deduplicado. Se reconciliaron unidades, proyección y registro de procesamiento.
- Consumidores: se observaron al menos dos consumidores efectivos en ambas colas, con prefetch configurado de diez. La prueba acotó el timeout a un segundo e indujo una operación de PostgreSQL de dos segundos para comprobar la recuperación por reintento. El mensaje JSON inválido fue a DLQ y una prueba aparte comprobó los intervalos del backoff aleatorizado.

La [ejecución de referencia](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47413122850) corresponde a una revisión posterior y se registra por separado.
