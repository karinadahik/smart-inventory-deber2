# Evidencia del candidato Spring Boot 4

El candidato `f7809a6` conserva Java 21 y usa Spring Boot 4.0.10 con Spring Framework 7.0.11. El digest local del laboratorio fue `sha256:cbe86dba4771fed6e0873b98986c9b21ac72bada74e5769ebd01a3a6aee63986`.

| Control | Evidencia |
|---|---|
| Maven y calidad | 29 Surefire y 17 Failsafe aprobadas. Checkstyle, Actionlint y Gitleaks aprobados. |
| Seguridad de imagen | [Trivy local](trivy-local.txt) devolvió 0 con y sin VEX, tras identificar Spring MVC 7.0.11. Los dos CVE del corte anterior no aparecieron en la imagen nueva con el filtro crítico. |
| Operación | [25 SAT](sat.txt), [rollback con saldos intactos](rollback.txt) y trazas Jaeger de recepción. |
| DAST | [ZAP pasivo general](zap-console.txt) y [GET autenticado](zap-auth-console.txt), ambos con 120 PASS, 0 WARN y 0 FAIL. |
| Rendimiento | [k6](k6.json) completó 30 GET y 30 POST sin errores. p95 de 12,06 ms y 38,17 ms, respectivamente. |
| Métricas | [Reintento real](prometheus-retries.json), [DLQ](prometheus-dlq.json), [recepción de alerta](alert-delivery-real-dlq.jsonl) y [panel aprovisionado en Grafana](grafana-verificado.json). Prometheus midió [368,17 s de antigüedad](prometheus-queue-age.json) y el receptor recibió [ConsumerQueueAging](alert-delivery-real-aging.jsonl). |
| CI remota | Siete checks aprobados en [Actions 47201496183](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47201496183). |
| GHCR | La identidad cargada en staging coincidió con la imagen recuperada de GHCR por el digest `sha256:6002e27066918860fdfc305989d1934a6fd0b057601191ddc5abf503a027582e`. Los reportes Trivy identificaron Spring MVC 7.0.11 y cero críticos con y sin VEX. [Resumen del digest](trivy-ghcr.txt) · [Ejecución con el artefacto candidate-registry-evidence](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47201496183). |
