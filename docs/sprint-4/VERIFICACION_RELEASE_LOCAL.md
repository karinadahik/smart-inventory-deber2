# Verificación local de recepción, promoción y observabilidad

El bloque de recepción, promoción y observabilidad de este documento registra la fase anterior. El [registro del candidato final](CANDIDATO_FINAL.md) identifica sus nuevas ejecuciones y digest.

Se ejecutó en la rama local `feature/final-compliance-smart-inventory` sobre `6161a9f4`, el 3 de diciembre de 2026. Las imágenes y contenedores de la prueba usaron una red Docker dedicada, sin puertos publicados. Se generaron credenciales distintas para cada ejecución.

## Recepción y pedido

`POST /api/v1/inventory/receipts` requiere el alcance `inventory:receive` y una clave de idempotencia por cliente. La recepción, el aumento de inventario y el evento quedan en una transacción. La proyección registra la recepción por ID para soportar redelivery. El pedido tiene una fila transaccional asociada a la reserva y el estado de inventario `STOCK_RESERVED`. `lastStatus` sigue siendo el estado de la reserva. La API de dashboard expone ambos y no atribuye estados de envío.

Maven y Checkstyle aprobaron 26 pruebas Surefire y 13 Failsafe, sin omisiones ni infracciones. Se verificó el contrato HTTP de recepción, rechazo de scope insuficiente, replay coherente, conflicto por reutilización incompatible y un solo aumento de stock.

El SAT ejecutado sobre la imagen obtuvo 25 comprobaciones aprobadas. SAT-0 recibió diez unidades en un lote vigente, repitió la solicitud con la misma clave y confirmó un solo aumento de stock. El dashboard registró la recepción y, tras la reserva, devolvió el pedido asociado y su estado de inventario. [Maven](resultados/fase3-local/maven.txt) · [SAT](resultados/fase3-local/sat.txt)

## DAST y rollback

ZAP ejecutó el escaneo pasivo del OpenAPI servido en el contenedor. Importó 16 URL y registró 120 comprobaciones aprobadas, cero fallos y cero advertencias, con código de salida 0. No se aplicaron excepciones ni correcciones posteriores para alterar este resultado. No se suministró una clave de API al escáner. [Resumen de ZAP](resultados/fase3-local/zap-console.txt) · [Reporte JSON](resultados/fase3-local/zap.json)

El candidato defectuoso se construyó sobre la imagen estable y permaneció en ejecución sin servidor HTTP. El health check impidió su promoción. El procedimiento restauró exactamente la imagen estable y reutilizó el mismo contenedor de PostgreSQL. Los cuatro lotes conservaron sus cantidades físicas y reservadas. Este ensayo cubre el reemplazo del binario con una base persistente durante la prueba. Queda fuera de su alcance una migración destructiva o un rollback remoto. [Registro con hashes y timestamps](resultados/fase3-local/rollback.txt)

## Observabilidad

- El log ECS de recepción contiene timestamp, nivel, servicio, `requestId`, `correlationId`, `traceId` y `spanId`. La búsqueda de las cinco credenciales generadas para el laboratorio no encontró coincidencias. La verificación cubre esa ejecución.
- Jaeger recibió seis spans con un mismo `traceId`. Incluye la recepción HTTP, el insert en Outbox/PostgreSQL, la publicación de Outbox, el envío AMQP, la recepción de la cola y el insert de la proyección en PostgreSQL. V4 conserva el contexto de propagación separado del envelope de negocio.
- El muestreo HTTP posterior al SAT obtuvo 22 respuestas 200 y 18 respuestas 429. Se consultaron las expresiones del dashboard directamente contra Prometheus. La consulta de errores 5xx quedó sin serie en ese muestreo. Las demás devolvieron muestras. Las reglas de error y latencia también se verificaron con series controladas en promtool.
- La edad de cola se calcula desde la marca temporal del mensaje al frente, para colas con mensajes disponibles y timestamp válido. El productor configura ese timestamp. [Documentación de RabbitMQ 3.13](https://www.rabbitmq.com/docs/3.13/prometheus)
- Alertmanager entregó cinco alertas de prueba al receptor local. Las alertas se inyectaron como eventos sintéticos para comprobar transporte. Las pruebas de promtool verificaron por separado la evaluación de reglas. No se verificó aún la entrega real de fallos de GitHub al receptor ni una notificación de guardia externa.

[Log JSON](resultados/fase3-local/structured-receipt.jsonl) · [Traza Jaeger](resultados/fase3-local/jaeger-receipt.json) · [Consultas PromQL](resultados/fase3-local/prometheus-panel-queries.json) · [Promtool](resultados/fase3-local/promtool.txt) · [Recepción local](resultados/fase3-local/alert-delivery-synthetic.jsonl)

## Reproducción

Ejecutar desde la raíz del proyecto con Docker Desktop. El script usa una imagen local construida desde el Dockerfile. Crea y limpia recursos con un nombre de ejecución nuevo.

```powershell
docker build -t smart-inventory-phase3-lab:local .
./scripts/verify-release-lab.ps1 -Image smart-inventory-phase3-lab:local
```

La promoción remota queda sujeta a [los gates y la configuración de GitHub](../security/POLITICA_Y_GATES.md). El runner de PR valida la imagen escaneada por su ID. En main y tags, staging usa la referencia OCI por digest. Las reglas de GitHub y la aprobación de releases siguen pendientes de activación autorizada.

El escaneo de la imagen local **bloqueó la promoción** con dos hallazgos críticos según Trivy. La prueba ZAP y el rollback pudieron completarse en el laboratorio. El tratamiento y las limitaciones del VEX se detallan en la política enlazada.

## Archivos de esta fase

- Recepción y pedido. `StockReceiptService.java`, `StockReceiptController.java`, `ApiKeyAuthFilter.java`, `ReservationService.java`, `DashboardQueryService.java`, `DashboardConsumer.java`, `RabbitConfig.java`, `application.yml`, `openapi/openapi.yaml` y V3.
- Trazabilidad. `CorrelationIdFilter.java`, `OutboxTracing.java`, `OutboxWriter.java`, `OutboxPublisher.java` y V4.
- CI e imagen. `.github/workflows/ci.yml`, `Dockerfile`, `.dockerignore`, `docker-compose.yml`, `docker-compose.ci.yml`, `scripts/ci-staging-up.sh`, `scripts/ci-staging-secrets.sh` y `scripts/codeql-gate.jq`.
- Operación y verificación. `scripts/sat.sh`, `scripts/verify-release-lab.ps1`, `ReservationFlowIT.java`, `docker-compose.alerting.yml`, archivos de `ops/` para Prometheus, Grafana y Alertmanager, y `docs/sprint-4/grafana/smart-inventory-observabilidad.json`.
- Documentación. Contrato `docs/events/stock-received.v1.json`, índice de eventos, política de gates, guion SAT, runbook y este registro.

## Ubicación de reportes

| Reporte | Archivo |
|---|---|
| Maven y Checkstyle | [maven.txt](resultados/fase3-local/maven.txt) |
| SAT | [sat.txt](resultados/fase3-local/sat.txt) |
| ZAP | [zap-console.txt](resultados/fase3-local/zap-console.txt) · [zap.json](resultados/fase3-local/zap.json) |
| Rollback | [rollback.txt](resultados/fase3-local/rollback.txt) |
| Escáneres y artefacto | [status.txt](resultados/fase3-local/status.txt) · [image-identity.txt](resultados/fase3-local/image-identity.txt) · [image.json](resultados/fase3-local/image.json) · [sca.json](resultados/fase3-local/sca.json) · [gitleaks.json](resultados/fase3-local/gitleaks.json) |
| Logs, traza y métricas | [structured-receipt.jsonl](resultados/fase3-local/structured-receipt.jsonl) · [jaeger-receipt.json](resultados/fase3-local/jaeger-receipt.json) · [prometheus-panel-queries.json](resultados/fase3-local/prometheus-panel-queries.json) |
| Evaluación y entrega | [promtool.txt](resultados/fase3-local/promtool.txt) · [alert-delivery-synthetic.jsonl](resultados/fase3-local/alert-delivery-synthetic.jsonl) |

La salida completa de Maven está en `target/compliance-phase3-verify.log`. Los reportes adicionales del ensayo están en `target/si-release-d09b18f4f6/`, incluidos `zap.html`, `application-metrics.txt`, `prometheus-targets.json` y `http-status-sample.txt`. Los logs de Trivy y Gitleaks están en `target/phase3-security/`. Maven generó el SBOM en `target/classes/META-INF/sbom/application.cdx.json`. Actionlint validó localmente el YAML del workflow y Docker Compose aceptó la configuración combinada.
