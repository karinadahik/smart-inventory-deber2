# Runbook: "Las reservas no se ven en el dashboard"

**Alertas relacionadas:** `OutboxBacklog`, `ConsumerQueueAging`, `DeadLetterQueueNotEmpty` (ver `ops/alerts.yml`).
**Responsable de guardia:** rol de guardia designado por el equipo. **Criterio de escalamiento propuesto:** `stale=true` por mas de 5 minutos. Esta condicion aun no esta configurada como alerta automatica.

## 1. Síntoma y alcance
- `GET /api/v1/dashboard/inventory` devuelve filas con `stale: true` o un `processingDelayMs` creciente.
- Alcance: ¿un SKU o todos? Si solo falta uno, sospechar de un mensaje envenenado; si faltan todos, del broker o del consumidor.

## 2. Diagnóstico (en este orden; **no purgar mensajes como primer paso**)
1. **Correlación:** tomar el `requestId` de la reserva (cabecera `X-Request-Id` de la respuesta) y buscarlo en los logs JSON: consultar los logs disponibles de la API y de `DashboardConsumer`, junto con el `correlation_id` del outbox. La ausencia de un log no demuestra por si sola donde se detuvo el procesamiento.
2. **Salud de dependencias:** `GET /actuator/health/readiness` (DB y broker).
3. **Outbox:** `select count(*) from outbox where published_at is null;` o la métrica `smartinventory_outbox_pending`. Si crece → el publicador no llega al broker.
4. **Broker:** consola `:15672`: profundidad y antigüedad de `dashboard.q` / `replenishment.q`, tasa de reintentos y contenido de `inventory.dlq`.
5. **Trazas:** si hay un backend de trazas configurado, consultar el `traceId`. En caso contrario, utilizar logs estructurados y el identificador de correlacion.

## 3. Mitigación segura
| Causa | Acción |
|---|---|
| Broker caído | Restaurar broker. El outbox conserva los eventos; el publicador reanuda solo. No reiniciar la API por esto. |
| Consumidor saturado | Subir `max-concurrency` o pausar productores temporalmente (bajar el rate limit). |
| Mensajes en DLQ | Inspeccionar el cuerpo y la causa en logs; corregir el consumidor o el dato **antes** de re-procesar. |
| Despliegue defectuoso | En el staging temporal de GitHub Actions, detener la validacion y limpiar el entorno. No existe rollback automatico a una version anterior. Un staging persistente requeriria desplegar nuevamente un tag previamente verificado. |

## 4. Recuperación
- Re-procesar la DLQ con *shovel* o re-publicación hacia el exchange `smartinventory.events`. Conservar el `eventId` original, verificar primero la causa del fallo y controlar los reintentos. La tabla `processed_event` proporciona deduplicacion, pero no garantiza que cualquier reprocesamiento sea seguro.
- Reconciliar: `reserved` por SKU en `batch` frente a `reservation_line`; el dashboard debe converger.
- Registrar aprendizaje: causa raíz, tiempo de detección/recuperación, mejora de alerta o prueba añadida.

### Fallos de consumidor y eventos sin ruta

- Consultar `smartinventory_messaging_listener_failures_total` para intentos fallidos y `smartinventory_dashboard_processing_failures_total` para fallos detectados por el consumidor del dashboard. El dashboard expone también `processingFailuresSinceStart` como contador local de la instancia. Un intento fallido puede recuperarse en el siguiente reintento.
- Consultar `sum(increase(smartinventory_messaging_listener_retries_total[5m]))` para reintentos completados, exitosos o fallidos. Un rechazo inicial de un mensaje ilegible aumenta el contador de fallos y puede aumentar la DLQ, mientras el contador de reintentos permanece estable. Correlacionar los tres indicadores antes de reprocesar.
- Los errores de JSON y argumentos inválidos se rechazan sin reintentos adicionales. Los fallos recuperables pueden reintentarse con espera exponencial aleatorizada. Cada transacción de consumo tiene un timeout configurable de cinco segundos por defecto.
- Si Outbox registra una devolución del broker, comprobar el binding antes de intentar republicar. La fila sigue pendiente y el publicador la vuelve a intentar. Las observaciones AMQP enlazan publicación y escucha cuando el backend de trazas está configurado. El salto desde la petición al publicador programado todavía se sigue por `correlationId`.

### Recuperación por mensaje en DLQ

1. Inspeccionar sin retirar definitivamente el mensaje. Identificar la cola de origen y el motivo en `x-death`. Validar `eventId`, versión, correlación y entidad afectada. Si el contenido está malformado, conservarlo en cuarentena para diagnóstico.
2. Corregir y verificar la causa. Durante el reproceso, leer con ack manual, preservar cuerpo y `eventId` y enviar únicamente a la cola original del consumidor fallido, con publicación obligatoria. Esto evita reenviar a consumidores que ya aplicaron el evento.
3. Confirmar que RabbitMQ aceptó la publicación y que no devolvió el mensaje. Tras confirmación, hacer ack en la DLQ. Si falla o vence la espera, devolver el mensaje a la DLQ para revisión. Si hubo confirmación pero falló el ack, la deduplicación por consumidor e ID protege el siguiente intento.
4. Reconciliar cantidades en `reservation_line` y `batch`, revisar `dashboard_view` y verificar un único registro del consumidor en `processed_event`. `MessagingFlowIT` ensayó esta secuencia con un fallo persistente inducido que agotó los reintentos. PostgreSQL y RabbitMQ eran descartables.

### Diagnóstico por trazas y promoción de candidato

Para seguir una recepción, consultar el `requestId` en el log estructurado del consumidor y abrir en Jaeger el `traceId` del mismo registro. Comprobar en orden la recepción HTTP, escritura en Outbox, publicación AMQP, consumidor y persistencia de la proyección. Si falta la última parte, comparar las filas de recepción y dashboard y revisar DLQ, edad real de cola y fallos del listener.

Antes de promover, conservar el ID o digest de la imagen saludable y una lectura de inventario de referencia. Ante un fallo del candidato, detener la promoción. Restaurar la imagen estable manteniendo la base, volver a comprobar salud, identificar la imagen en ejecución y comparar los saldos. Consultar [el laboratorio de verificación](sprint-4/VERIFICACION_RELEASE_LOCAL.md) para reproducir las comprobaciones.

En el candidato final, una entrada de diagnóstico rechazada por el consumidor elevó la profundidad de `inventory.dlq` a 1. Tras mantenerse la condición, Prometheus disparó `DeadLetterQueueNotEmpty` y el receptor local registró su entrega. El [registro final](sprint-4/CANDIDATO_FINAL.md) enlaza la métrica, la alerta activa y el comprobante, además del rollback posterior. El receptor de fallos reales de GitHub requiere configuración y verificación autorizada.
