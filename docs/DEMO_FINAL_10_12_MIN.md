# Guion de demostración final — 10 a 12 minutos

**Estado de la evidencia audiovisual:** no se adjunta grabación ni enlace verificado. Este archivo es un guion de demostración, **no acredita su ejecución**. Si el docente exige un enlace a video, debe añadirse uno real antes de entregar.

| Tiempo sugerido | Acción en la demostración | Evidencia |
|---|---|---|
| 0:00–1:00 | Problema, alcance vertical y US-01 a US-04 | `README.md`, `docs/BACKLOG_TRAZABILIDAD.md` |
| 1:00–2:30 | API versionada, seguridad por scopes, errores `problem+json` | `openapi/openapi.yaml`, Swagger UI |
| 2:30–4:00 | Reserva FEFO e idempotencia; Outbox y consumidores | `docs/adr/`, `docs/events/`, `scripts/sat.sh` |
| 4:00–5:30 | Pruebas de dominio, integración y contrato. Mostrar el SAT histórico y explicar los nuevos controles de SAT-1 y SAT-4 pendientes de ejecución integral. | `src/test/`, [guion SAT](sat.md) y capturas del Sprint 3 |
| 5:30–7:00 | Seguridad DevSecOps, CI/CD y prueba controlada de fallo | `.github/workflows/ci.yml`, capturas del Sprint 3 |
| 7:00–8:30 | Grafana, Prometheus, RabbitMQ y alertas | `docs/sprint-4/capturas/`, `ops/alerts.yml` |
| 8:30–9:30 | k6 baseline, latencias y limitación del ensayo | `docs/sprint-4/resultados/ANALISIS_K6.md` |
| 9:30–10:30 | Mostrar Jaeger y el ID de correlación. Recorrer SAT-9 y el runbook para explicar recuperación del broker y entrega a los dos consumidores. | [Registro SAT-9](sprint-4/resultados/SAT9_ejecucion.txt), [trazabilidad](sprint-4/resultados/ANALISIS_TRAZABILIDAD.md) y [runbook](runbook.md) |
| 10:30–12:00 | Mostrar Checkstyle y la CI de `2e7dcab`, el corte publicado `v1.0.2` y los pendientes de DLQ, reservas, trazas hasta consumidores y gobernanza. | [CI de `2e7dcab`](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/45912739074), [release `v1.0.2`](https://github.com/karinadahik/smart-inventory-deber2/releases/tag/v1.0.2) e [índice de evidencias](ENTREGA_Y_RUBRICA.md). Las capturas E08–E10 del Sprint 4 documentan `v1.0.0`. |

## Preguntas que conviene preparar

- ¿Por qué Outbox evita perder un evento entre commit y publicación? ¿Por qué aún puede haber duplicados?
- ¿Por qué FEFO usa bloqueo pesimista? ¿Cómo se verifica la no sobreasignación?
- ¿Por qué GitHub Actions y no Jenkins/Argo CD en este laboratorio?
- ¿Qué demuestra la prueba k6 y qué **no** demuestra?
- ¿Qué diferencia hay entre bloqueo de un smoke test y rollback real?

**Recomendación:** si se graba la demo, vincular aquí el video real y fecha de grabación; no reemplazar con un enlace ficticio.
