# Verificación del candidato final de Smart Inventory

El candidato local examinado el 3 de diciembre de 2026 es `smart-inventory-final-lab:verified`, digest `sha256:3efc9e75e2a2153b878ab3830795d7c0f6e1eb438d849fcbba7e81f588e7f589`. Se construyó desde la rama `feature/final-compliance-smart-inventory` con Docker Desktop. Los datos utilizados fueron descartables. La rama local parte de `6161a9f4`.

| Requisito | Entorno y comando | Resultado y ubicación |
|---|---|---|
| Construcción, estilo, tests y contrato | Copia temporal del código final con Java 21 y Testcontainers. `mvn -o -B -ntp clean org.apache.maven.plugins:maven-checkstyle-plugin:3.6.0:check -Dcheckstyle.config.location=config/checkstyle.xml -Dcheckstyle.includeResources=false -Dcheckstyle.includeTestResources=false verify` | 26 Surefire, 14 Failsafe, cero infracciones. [maven.txt](resultados/candidato-final/maven.txt) |
| Configuración CI/staging | Actionlint 1.7.7 y `docker compose config --quiet` con overrides de CI, trazas y alertas | Ambos código 0. [config.txt](resultados/candidato-final/config.txt) |
| Artefacto e inventario | `docker build -t smart-inventory-final-lab:verified .` y `./scripts/verify-release-lab.ps1 -Image smart-inventory-final-lab:verified` | Imagen local no privilegiada. Salud y 25 SAT aprobados. [SAT](resultados/candidato-final/sat.txt) |
| DAST y seguridad HTTP | ZAP `zap-api-scan.py -f openapi -S -s`, sin credenciales, e IT/SAT autenticados con credenciales descartables | ZAP 120 PASS, cero advertencias y fallos. Los IT/SAT verificaron autorización, filtros, validación, errores y cabeceras. [ZAP](resultados/candidato-final/zap.json) · [Matriz HTTP](../security/POLITICA_Y_GATES.md#matriz-http) |
| Rollback | Mismo laboratorio, servidor HTTP detenido solo en la imagen defectuosa | Promoción detenida por salud. Restauración del mismo digest con PostgreSQL conservado y saldos equivalentes. [rollback.txt](resultados/candidato-final/rollback.txt) |
| Rendimiento | k6 0.54.0, después de restaurar el candidato, 1 VU por fase | 30 GET 200, 30 POST 201, 0 errores. p95 11,89 ms y 37,92 ms respectivamente. [k6.json](resultados/candidato-final/k6.json) |
| Observabilidad | Consulta API local de Jaeger y Prometheus. Log ECS del consumidor | Una traza de recepción con DB, Outbox y AMQP. Ausencia observada de las cinco credenciales. [Jaeger](resultados/candidato-final/jaeger-receipt.json) · [Log](resultados/candidato-final/structured-receipt.jsonl) · [Targets](resultados/candidato-final/prometheus-targets.json) |
| Alertas | Mensaje de diagnóstico dirigido a la cola de dashboard. Prometheus y Alertmanager locales | La métrica mostró un mensaje en DLQ y la alerta llegó al receptor antes de enviar los eventos sintéticos. [Métrica DLQ](resultados/candidato-final/prometheus-dlq.json) · [Alertas activas](resultados/candidato-final/prometheus-active-alerts.json) · [Entrega real](resultados/candidato-final/alert-delivery-real-dlq.jsonl) |
| Otras señales | Reglas con promtool y prueba de transporte sintética | Reglas aprobadas y cinco eventos sintéticos entregados. La integración con GitHub conserva su verificación pendiente. [Promtool](resultados/candidato-final/promtool.txt) · [Transporte](resultados/candidato-final/alert-delivery-synthetic.jsonl) |

El primer clean local necesitó resolver una dependencia del plugin. La siguiente pasada encontró que una desconexión podía agotar el pool antes de crear la transacción y devolver 500. Se corrigió la clasificación de fallos de conexión en `GlobalExceptionHandler.java` y se repitieron clean verify, el build y los ensayos Docker. Los resultados de esta tabla son de la ejecución posterior a la corrección.

## Reportes adicionales

Los originales del laboratorio incluyen `target/si-release-e1aacb9177/zap.html`, `application-metrics.txt`, `http-status-sample.txt`, `zap-console.txt` y `k6-console.txt`. La ejecución Maven completa está en `target/final-maven-after-fix.log`; el SBOM original está en `target/final-cyclonedx.json`. Los artefactos de una fase anterior se conservan en los registros versionables de esa fase y en la copia temporal del antiguo `target`.

## Seguridad del artefacto

Se extrajeron el índice OCI, el manifiesto amd64 y el digest de su configuración desde `docker image save`. Ambos JSON de Trivy identificaron esa misma configuración. El producto OCI del VEX de ensayo se delimitó al digest del índice y a `spring-webmvc:6.2.19`. Los dos escaneos del archivo conservaron ambos hallazgos y devolvieron 1. Los reportes no incluyeron `RepoDigests`, aunque el índice interno del archivo sí mantenía su digest. El VEX de ensayo se preserva como evidencia y no se usa para autorizar promociones. [Identidad verificada](resultados/candidato-final/imagen-oci-verificada.json) · [Antes](resultados/candidato-final/image-before.json) · [Después](resultados/candidato-final/image-after.json) · [VEX de ensayo](resultados/candidato-final/candidate.openvex.json)

Trivy SCA y Gitleaks sobre historial y `src/` devolvieron 0. Los resultados están en [status.txt](resultados/candidato-final/status.txt), [sca.json](resultados/candidato-final/sca.json), [gitleaks.json](resultados/candidato-final/gitleaks.json) y [gitleaks-source.json](resultados/candidato-final/gitleaks-source.json). No se ejecutó CodeQL real. La comparación conserva el gate de imagen y la política SARIF existente.

## Archivos de esta fase

- Código y verificación: `GlobalExceptionHandler.java`, `ReservationFlowIT.java` y `openapi/openapi.yaml`.
- Laboratorio operativo: `scripts/verify-release-lab.ps1`, `ops/prometheus.yml` y `ops/alert-receiver.py`.
- Documentación creada: `docs/AUDITORIA_FINAL.md`, `docs/CIERRE_GITHUB.md`, ADR 0004 y este registro.
- Documentación actualizada: README, backlog y Definition of Done, guion de demo, runbook, índice de evidencias, README de los cuatro sprints, changelog del Sprint 4, verificación de release de fase anterior y análisis k6.
- Reportes nuevos: archivos bajo `docs/sprint-4/resultados/candidato-final/`. Los reportes originales de escaneo y el archivo de imagen permanecen bajo `target/final-security-verified/` y se excluyen de versionado si ya existe una copia sanitizada arriba.
