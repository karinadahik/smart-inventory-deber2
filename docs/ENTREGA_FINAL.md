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

El corte validado `bdb298d` usa Spring Boot 4.0.10 con Java 21. Sus siete checks remotos pasaron y Trivy reportó cero vulnerabilidades críticas con y sin VEX sobre el digest GHCR `sha256:667842840efa7d9247aabff61eeddf2b94314f80417edacc60c15e8544bae9bb`. La evidencia previa incluye 46 pruebas Maven, 25 comprobaciones SAT y 120 PASS de ZAP. La revisión y la promoción de `v1.1.0` siguen pendientes. [CI del corte validado](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47206406125) · [Validación del candidato](sprint-4/resultados/candidato-boot4/RESUMEN.md) · [Estado de gobernanza](CIERRE_GITHUB.md).

## Revisión y publicación

La rama evaluable es `feature/final-compliance-smart-inventory`. La pestaña Commits del PR #15 identifica el corte de entrega, que incorpora la evidencia del candidato técnico `f7809a6` y del [fallo controlado](sprint-4/resultados/candidato-boot4/pipeline-alert-proof.txt).

Solicitud preparada para un colaborador autorizado con permiso de escritura en el repositorio. Revisar la cabecera del PR, comprobar el digest, los checks y la rúbrica, y emitir una revisión independiente en GitHub. Para `production-approval`, el revisor designado requiere al menos lectura y debe ser distinto de quien inicia el despliegue. Activar revisión requerida, impedir autoaprobación y mantener la restricción `v*`. La publicación debe esperar la aprobación efectiva del entorno.

El aviso interno quedó verificado en Actions. La entrega por correo o a un receptor institucional conserva un pendiente distinto.
