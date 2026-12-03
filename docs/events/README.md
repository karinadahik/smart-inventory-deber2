# Contratos de eventos y topología de mensajería

Los contratos se basan en `EventEnvelope`, los payloads enviados por `ReservationService`, `ReplenishmentConsumer` y `ReplenishmentService`, y las constantes de `RabbitConfig`. Todos usan `schemaVersion: 1` y `producer: smart-inventory`.

| Evento y contrato v1 | Emisor del código | Routing key (`smartinventory.events`) | Destino configurado |
|---|---|---|---|
| [`inventory.stock-reserved`](stock-reserved.v1.json) | `ReservationService` vía Outbox | `inventory.stock-reserved` | `dashboard.q` y `replenishment.q` |
| [`inventory.stock-received`](stock-received.v1.json) | `StockReceiptService` vía Outbox | `inventory.stock-received` | `dashboard.q` |
| [`replenishment.suggestion-opened`](suggestion-opened.v1.json) | `ReplenishmentConsumer` vía Outbox | `replenishment.suggestion-opened` | `replenishment.integration.q` |
| [`replenishment.suggestion-approved`](suggestion-approved.v1.json) | `ReplenishmentService` vía Outbox | `replenishment.suggestion-approved` | `replenishment.integration.q` |

La cola de integración es durable y conserva cada mensaje por hasta siete días mientras espera al sistema de compras. La aplicación no ejecuta un consumidor que descarte esos eventos. `MessagingFlowIT` actúa como suscriptor de prueba con RabbitMQ real y valida ambos payloads. Un mensaje devuelto por falta de binding conserva su fila pendiente en Outbox. La confirmación del broker y la ausencia de devolución acreditan enrutamiento, mientras que la prueba del suscriptor verifica recepción.

La entrega es al menos una vez para los eventos que tienen consumidores; se exige deduplicación por `eventId`. No interpretar la existencia del esquema como una prueba de entrega.

## Evolución de contratos

`OpenApiCompatibilityTest` usa el corte publicado `6161a9f4` para comprobar OpenAPI v1 y los tres esquemas de eventos presentes en ese corte. La recepción se incorporó después y se verifica con el payload real de integración. El gate conserva operaciones, restricciones, campos obligatorios y tipos. También prueba, sobre copias en memoria, que retirar una operación HTTP o alterar los campos obligatorios de un evento provoca un rechazo. Las pruebas de CI requieren el historial Git que contiene el corte.

Para un cambio aditivo, conserva el esquema anterior, agrega campos opcionales y comprueba lectura y publicación con los consumidores existentes. Si cambia un requisito, un tipo o el significado de un campo, publica una versión nueva del esquema o de la API. En eventos, actualiza `schemaVersion`, enseña al consumidor a leer ambas versiones antes de cambiar el productor y mantiene la anterior durante la ventana acordada. Retira la versión anterior después de comprobar que ya no se usa y documentar el plan de reversión.
