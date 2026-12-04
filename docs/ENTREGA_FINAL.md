# Smart Inventory · Deber 2

Aplicación Java 21 para recepción y consulta de existencias, reserva FEFO, reposición y proyección de inventario del pedido. El recorrido usa PostgreSQL, RabbitMQ y Outbox.

## Código y ejecución

- [PR académico #15](https://github.com/karinadahik/smart-inventory-deber2/pull/15).
- [Inicio del laboratorio y servicios](../README.md).
- [Contrato HTTP versionado](../openapi/openapi.yaml) y [contratos de eventos](events/README.md).
- [Diagnóstico y recuperación](runbook.md).

## Defensa y evaluación

- La sesión DAST autenticada de inventario se ejecutó en staging. La suite HTTP verifica errores 400 y 404 de reposición con Problem Details y correlación.
- [Guion de 10–12 minutos](DEMO_FINAL_10_12_MIN.md).
- [Índice de capturas y evidencias](evidencias-finales/INDICE.md).
- [Backlog y trazabilidad](BACKLOG_TRAZABILIDAD.md).
- [Matriz de los 100 criterios](AUDITORIA_FINAL.md).

## Corte y promoción

El corte técnico evaluado es `841548206c58ce7186f3cd377a0cf0167366ee1d` en `feature/final-compliance-smart-inventory`. Usa Java 21 y Spring Boot 4.0.10. Pasaron 47 pruebas Maven, Checkstyle y siete checks remotos. Trivy reportó cero críticas con y sin VEX para `sha256:85885e2da78ee33532ec22d3d2ea8643325fceac452c2a7b9dc5b3bf851bff0b`. Los reportes originales están en el artefacto `candidate-registry-evidence` de la ejecución. GitHub requiere iniciar sesión para descargarlos. [CI y artefactos](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47401316727).

Las 29 capturas y los resultados históricos conservan su procedencia. También están disponibles el [registro técnico de Sprint 3](sprint-3/CIERRE.md) y la [retrospectiva de Sprint 4](sprint-4/RETROSPECTIVA.md).

La cabecera del PR contiene el cierre documental y sus propios checks. [Commit de entrega](https://github.com/karinadahik/smart-inventory-deber2/pull/15/commits) · [CI de la entrega](https://github.com/karinadahik/smart-inventory-deber2/pull/15/checks).

## Estado del proyecto

| Área | Estado y siguiente paso |
|---|---|
| Integración | El PR #15 permanece abierto. La política de protección de `main` exige controles de integración aprobados y la aprobación del PR por un revisor distinto de quien incorporó el último cambio. La aprobación requerida aún no consta. |
| Gestión de versiones | `v1.1.0` es un candidato sin publicar. La promoción requiere validar el commit integrado, comprobar la imagen por digest y obtener la aprobación del release en `production-approval`. |
| Demostración | El ensayo técnico está documentado. Falta realizar la sustentación ante el profesor. |
| Registros de proyecto | Los sprints 1 y 2 incluyen reconstrucciones documentales. Las actas originales de revisión que no se localizaron siguen sin acreditarse. |
| Avisos de CI | La notificación dentro de Actions se verificó. La entrega por correo o a un receptor institucional permanece sin comprobar. |

[Política de integración y procedimiento de promoción](CIERRE_GITHUB.md) · [Notas de versión](sprint-4/RELEASE_NOTES.md) · [Registro del ensayo](DEMO_FINAL_10_12_MIN.md#resultado-observado-del-ensayo-del-4-de-diciembre-de-2026).
