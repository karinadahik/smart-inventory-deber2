# Backlog priorizado y matriz de trazabilidad — Smart Inventory

**Fuente:** historias US-01 a US-04 y requisitos no funcionales de la consigna académica; correspondencia revisada contra los archivos existentes del proyecto. **Esta es una reconstrucción documental de la entrega**, no un export de tablero histórico de Jira/Trello ni un registro de estimaciones reales del equipo.

## Prioridad y vínculos

| Prioridad | Historia | Aceptación verificable | Endpoint o evento | Implementación | Pruebas/evidencias |
|---|---|---|---|---|---|
| P1 | **US-01** Consultar stock por SKU, ubicación y lote | Filtros, orden/paginación; físico, reservado, disponible; respuesta documentada si no hay stock | `GET /api/v1/inventory` | `InventoryController`, `InventoryQueryService` | `OpenApiContractTest`, SAT-1, `openapi/openapi.yaml` |
| P1 | **US-02** Reserva FEFO e idempotente | Reserva atómica; primero lote de vencimiento anterior y no vencido; repetición no duplica reserva; concurrencia no sobreasigna | `POST /api/v1/reservations` y `inventory.stock-reserved` | `ReservationService`, `FefoAllocationPolicy`, `OutboxWriter` | `FefoAllocationPolicyTest`, `ReservationFlowIT`, SAT-3/4/5 |
| P2 | **US-03** Sugerencias de reposición | Regla de umbral, una sugerencia OPEN por SKU, aprobación con transición válida, idempotencia por evento | `GET/POST /api/v1/replenishment/suggestions` | `ReorderPointRule`, `ReplenishmentConsumer`, `ReplenishmentService` | `ReorderPointRuleTest`, SAT-7/8 |
| P2 | **US-04** Dashboard actualizado por eventos | Consumo eventual, `lastUpdatedAt`, `processingDelayMs`, `stale` | `GET /api/v1/dashboard/inventory` | `DashboardConsumer`, `DashboardQueryService` | SAT-6, [runbook](runbook.md) |

## NFR prioritarios

| NFR | Evidencia implementada | Estado de verificación y límite |
|---|---|---|
| Seguridad por cliente/scope y errores coherentes | `ApiKeyAuthFilter`, `GlobalExceptionHandler`, `openapi/openapi.yaml` | SAT-2 y CI/SAST/SCA; API keys solo de desarrollo, no OIDC de producción |
| Integridad bajo concurrencia | Bloqueo SQL FEFO, `CHECK`, `ReservationFlowIT` | Suite CI `mvn verify` verde; test de 50 hilos existe |
| Idempotencia y entrega de eventos | `OutboxWriter`, `ProcessedEvents`, colas/DLQ | SAT-9 histórico y `MessagingFlowIT` comprueban recuperación, deduplicación y reproceso de DLQ. |
| Rate limit y resiliencia | `RateLimitFilter`, `TokenBucketLimiter`, `FixedWindowLimiter` | Test comparativo y captura E14 de Sprint 3; limitación por instancia |
| Rendimiento p95 | `scripts/k6/inventory-read.js`, `perf/reserve.js` | Línea base histórica GET: p95 18,73 ms. [SAT-10 local](sprint-4/resultados/ANALISIS_K6.md): p95 7,63 ms en consulta y 31,56 ms en reserva, con 30 respuestas exitosas por operación. |
| Operabilidad | Actuator, Prometheus, Grafana, Jaeger, alertas y `docs/runbook.md` | Traza de recepción hasta PostgreSQL, reintento registrado y entrega local de alerta de DLQ. |

## Calidad y limitaciones complementarias

Consultar [calidad del pipeline y límites no acreditados](CALIDAD_Y_LIMITACIONES.md), [triaje DAST](security/DAST_TRIAGE.md) y [topología de eventos](events/README.md).

## Plan de verificación y prioridades pendientes

### Tareas del candidato y criterio de cierre

| Historia | Criterio y tarea | Endpoint o evento | Código y datos | Prueba y evidencia | Revisión |
|---|---|---|---|---|---|
| US-01 | T1. Recibir una vez, consultar saldos, filtros y página vacía | POST de recepciones, GET de inventario, stock-received | StockReceiptService, InventoryQueryService, stock_receipt, batch y outbox | SAT-0/1 y ReservationFlowIT | Candidato local. Revisión humana pendiente |
| US-02 | T2. Excluir vencidos, aplicar FEFO y conservar atomicidad e idempotencia | POST de reservas, stock-reserved | ReservationService, FefoAllocationPolicy, reservation, reservation_line e idempotency_key | SAT-3/4/5 y concurrencia de Failsafe | PR #14 acredita un corte anterior. Candidato pendiente |
| US-03 | T3. Generar, consultar, aprobar y publicar sugerencias | GET/POST de reposición, suggestion-opened/approved | ReplenishmentConsumer, ReplenishmentService y replenishment_suggestion | SAT-7/8 y MessagingFlowIT | Candidato local. Revisión humana pendiente |
| US-04 | T4. Proyectar recepción y reserva, distinguir pedido y reserva y mostrar frescura | GET de dashboard, stock-received/reserved | DashboardConsumer, DashboardQueryService, inventory_order, dashboard_receipt y dashboard_view | SAT-0/6, recuperación y Jaeger | Candidato local. Revisión humana pendiente |

La Definition of Done exige contrato compatible, pruebas reproducibles, evidencia enlazada a la versión y tratamiento de hallazgos. Para publicar exige además revisión humana, gates del digest, staging, SAT/DAST y aprobación del entorno. El estado de cada requisito queda en la [auditoría final](AUDITORIA_FINAL.md). Estas tareas son una reconstrucción actual para el cierre.

1. **Comprobado:** CI de PR #8 y `main` (#45863252563), staging temporal, SAT-1 a SAT-8, DAST pasivo, trazas recibidas y release etiquetado.
2. **Pendiente o limitado:** notificación real de alertas, rollback persistente y demostración final. SAT-10 se verificó con carga ligera en un laboratorio local.
3. **Defectos tratados:** cabeceras HTTP detectadas con ZAP y corregidas en Sprint 3; exportación OTLP y métricas detalladas de RabbitMQ corregidas en Sprint 4. Ver documentación de esos sprints.

[Historial de los sprints](ENTREGA_Y_RUBRICA.md) · [Guion de demostración](DEMO_FINAL_10_12_MIN.md)

Las tareas T1 a T4 se verificaron en el nuevo laboratorio con 25 comprobaciones SAT y pruebas de contrato de Spring y RabbitMQ. El [cierre técnico](sprint-4/resultados/cierre-tecnico/RESUMEN.md) enlaza las pruebas, el informe de operación y el [PR #15](https://github.com/karinadahik/smart-inventory-deber2/pull/15) del corte remoto. La actualización del backlog es una reconstrucción del cierre actual. La revisión humana y las actas conservan su estado histórico.

## Reconstrucción retrospectiva de las revisiones por sprint

Los resultados y aprendizajes se reconstruyen a partir de los artefactos disponibles. La revisión técnica indicada identifica lo que se puede evaluar hoy. Las actas y participantes solo se atribuyen cuando existe un registro original.

| Sprint y objetivo | Backlog y resultado verificable | Revisión técnica y aprendizaje |
|---|---|---|
| [1. Requisitos, arquitectura y contratos](sprint-1/README.md) | Priorizar US-01 a US-04, modelar lotes y definir HTTP y eventos. El bootstrap `d7f253b` aporta contrato, código, esquema y pruebas. | Contrastar las historias con OpenAPI y los ADR. Fijar ejemplos y errores temprano reduce ambigüedad. Acta original sin localizar. |
| [2. Implementación vertical](sprint-2/README.md) | T1/T2, consulta y reserva FEFO, persistencia y Outbox. El recorrido inicial se puede inspeccionar en `d7f253b`; la recepción idempotente del candidato llegó después en `f4e3c0f`. | Revisar reserva, transacción y contrato mediante pruebas. Separar el commit de negocio de la entrega asíncrona obliga a probar ambos límites. Acta original sin localizar. |
| [3. CI/CD y resiliencia](sprint-3/README.md) | T3 y comprobaciones transversales de SAT, DAST, colas y rate limiting. `d467f7e` conserva el cierre técnico y capturas; el análisis ZAP posterior a las correcciones tiene 120 PASS. | Comparar bloqueo y recuperación del pipeline, hallazgos y mitigación. [Cierre original](sprint-3/CIERRE.md). Se conserva la diferencia entre revisión técnica y acta de ceremonia. |
| [4. Operación y versiones](sprint-4/README.md) | T4 y requisitos de frescura, métricas, trazas, rendimiento y release. `10d4e92` aporta observabilidad y [PR #8](https://github.com/karinadahik/smart-inventory-deber2/pull/8) integra `v1.0.0`. | Mostrar métricas, p95 y trazas. La [retrospectiva versionada](sprint-4/RETROSPECTIVA.md) registra el aprendizaje sobre métricas de cola, configuración OTLP y dispersión de evidencias. |
