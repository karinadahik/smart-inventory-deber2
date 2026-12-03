# Smart Inventory · Deber 2

Aplicación Java 21 para recepción y consulta de existencias, reserva FEFO, reposición y proyección de inventario del pedido. El recorrido usa PostgreSQL, RabbitMQ y Outbox.

## Código y ejecución

- [PR académico #15](https://github.com/karinadahik/smart-inventory-deber2/pull/15).
- [Inicio del laboratorio y servicios](../README.md).
- [Contrato HTTP versionado](../openapi/openapi.yaml) y [contratos de eventos](events/README.md).
- [Diagnóstico y recuperación](runbook.md).

## Defensa y evaluación

- [Guion de 10–12 minutos](DEMO_FINAL_10_12_MIN.md).
- [Índice de capturas y evidencias](evidencias-finales/INDICE.md).
- [Backlog y trazabilidad](BACKLOG_TRAZABILIDAD.md).
- [Matriz de los 100 criterios](AUDITORIA_FINAL.md).

## Corte y promoción

El corte de referencia `38fb856` tiene [CI aprobado](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47155829293) y [resultados de laboratorio](sprint-4/resultados/cierre-tecnico/RESUMEN.md). Los releases publicados corresponden a cortes anteriores. El nuevo candidato requiere evidencia del escaneo de su imagen y revisión independiente. [Estado de gobernanza](CIERRE_GITHUB.md).

El candidato del PR migra a Spring Boot 4.0.10 con Java 21. La validación local de código registró 29 pruebas Surefire y 17 Failsafe aprobadas, con PostgreSQL y RabbitMQ descartables. El PR enlaza los checks y el digest del candidato cuando el registro los confirma.
