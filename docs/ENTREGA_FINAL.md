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

El candidato `f7809a6` usa Spring Boot 4.0.10 con Java 21. Registró 46 pruebas Maven y siete checks remotos aprobados. Trivy devolvió 0 localmente y confirmó cero críticos con y sin VEX sobre el digest exacto de GHCR. La estimación de la rúbrica es 9,35/10. La integración y el release esperan revisión y aprobación independientes. [Validación del candidato](sprint-4/resultados/candidato-boot4/RESUMEN.md) · [GitHub Actions](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47201496183).

## Revisión y publicación

La rama evaluable es `feature/final-compliance-smart-inventory`. La pestaña Commits del PR #15 identifica el corte de entrega, que incorpora la evidencia del candidato técnico `f7809a6` y del [fallo controlado](sprint-4/resultados/candidato-boot4/pipeline-alert-proof.txt).

Solicitud preparada para un colaborador autorizado con permiso de escritura en el repositorio. Revisar la cabecera del PR, comprobar el digest, los checks y la rúbrica, y emitir una revisión independiente en GitHub. Para `production-approval`, el revisor designado requiere al menos lectura y debe ser distinto de quien inicia el despliegue. Activar revisión requerida, impedir autoaprobación y mantener la restricción `v*`. La publicación debe esperar la aprobación efectiva del entorno.

El aviso interno quedó verificado en Actions. La entrega por correo o a un receptor institucional conserva un pendiente distinto.
