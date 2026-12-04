# Smart Inventory · Deber 2

Aplicación Java 21 para recepción y consulta de existencias, reserva FEFO, reposición y proyección de inventario del pedido. El recorrido usa PostgreSQL, RabbitMQ y Outbox.

## Código y ejecución

- [PR académico #15](https://github.com/karinadahik/smart-inventory-deber2/pull/15).
- [Inicio del laboratorio y servicios](../README.md).
- [Contrato HTTP versionado](../openapi/openapi.yaml) y [contratos de eventos](events/README.md).
- [Diagnóstico y recuperación](runbook.md).

## Defensa y evaluación

- Estimación provisional de **9,42/10** según los ocho bloques de la consigna. La sesión DAST autenticada de inventario en staging satisface el alcance solicitado. La suite HTTP comprueba además errores 400 y 404 de reposición con Problem Details y correlación.
- [Guion de 10–12 minutos](DEMO_FINAL_10_12_MIN.md).
- [Índice de capturas y evidencias](evidencias-finales/INDICE.md).
- [Backlog y trazabilidad](BACKLOG_TRAZABILIDAD.md).
- [Matriz de los 100 criterios](AUDITORIA_FINAL.md).

## Corte y promoción

El corte técnico evaluado es `0a35e1717c7f56ab9ec331c2e016d9d254654fa2` en `feature/final-compliance-smart-inventory`. Usa Java 21 y Spring Boot 4.0.10. Pasaron 47 pruebas Maven, Checkstyle y siete checks remotos. Trivy reportó cero críticas con y sin VEX para `sha256:f7d88aa1354da81e88daa108c669d58eb872686fca2e43458d89a3660d6d3404`. [CI](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47211739765) · [Reportes Trivy](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47211739765/artifacts/15777189624).

Las 29 capturas y los resultados históricos conservan su procedencia. También están disponibles el [registro técnico de Sprint 3](sprint-3/CIERRE.md) y la [retrospectiva de Sprint 4](sprint-4/RETROSPECTIVA.md).

La cabecera del PR contiene el cierre documental y sus propios checks. [Commit de entrega](https://github.com/karinadahik/smart-inventory-deber2/pull/15/commits) · [CI de la entrega](https://github.com/karinadahik/smart-inventory-deber2/pull/15/checks).

## Revisión y publicación

El PR sigue bloqueado a la espera de una revisión independiente. La estimación condicionada a revisión, integración y publicación es 9,72/10. [Procedimiento de cierre](ESTADO_CONTINUACION.md).

El aviso interno quedó verificado en Actions. La entrega por correo o a un receptor institucional conserva un pendiente distinto.
