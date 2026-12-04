# Sprint 1 — Requisitos, arquitectura y contratos iniciales

## Reconstrucción documental del 3 de diciembre de 2026

Se enlazaron las tareas T1–T4, el contrato de recepción y los criterios de la Definition of Done en el [backlog final](../BACKLOG_TRAZABILIDAD.md). Esta actualización documenta artefactos técnicos del cierre. La actualización se preparó para la entrega actual. Las revisiones y retrospectivas históricas conservan la evidencia disponible.

**Tipo de documento:** reconstrucción de evidencias a partir de los archivos versionados del proyecto. No se dispone en este paquete de un acta histórica de Sprint 1 ni de capturas de su revisión original. Esta clasificación **no afirma** que existió una ceremonia documentada.

## Objetivo de Sprint 1 (según consigna)
Definir alcance vertical, historias US-01 a US-04, criterios de aceptación, contrato de API, evento y decisiones de arquitectura antes de implementar.

## Artefactos existentes y trazabilidad

| Entregable | Evidencia real en el repositorio |
|---|---|
| Historias, prioridad, criterio de aceptación, ruta, pruebas | [Backlog y trazabilidad](../BACKLOG_TRAZABILIDAD.md) |
| Contrato HTTP versionado | [`openapi/openapi.yaml`](../../openapi/openapi.yaml) |
| Contrato del evento | [`docs/events/stock-reserved.v1.json`](../events/stock-reserved.v1.json) |
| ADR de Outbox e idempotencia | [`ADR-0001`](../adr/0001-outbox-y-consumidores-idempotentes.md) |
| ADR de FEFO y concurrencia | [`ADR-0002`](../adr/0002-fefo-con-bloqueo-pesimista.md) |
| ADR de rate limiting | [`ADR-0003`](../adr/0003-estrategia-de-rate-limit.md) |
| Plan de aceptación | [`docs/sat.md`](../sat.md) |
| Requisitos no funcionales | [Backlog](../BACKLOG_TRAZABILIDAD.md) y [README](../../README.md) |

## Alcance y decisiones

- Recorrido vertical: consultar inventario → reservar con FEFO → persistir evento en Outbox → consumidores de dashboard y reposición.
- API HTTP v1 y esquema de evento JSON; acceso por API key y scopes (diseño de laboratorio).
- Separar reglas de dominio de adaptadores web y mensajería.
- Registrar decisiones y costes en ADR, sin atribuir a esa documentación una fecha de aprobación que no esté respaldada.

También se documentaron los eventos de sugerencias y sus límites de entrega en [`docs/events/README.md`](../events/README.md).

## Cierre documental retrospectivo

Los contratos, ADR y el guion SAT documentan los artefactos del sprint. La evidencia original de planificación y el acta de revisión no están disponibles.
