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

### Recorrido actualizado del candidato local (11:30)

Antes de la defensa, preparar una base descartable con V9000 según [el guion SAT](sat.md#preparación-del-laboratorio). Usar credenciales de laboratorio y confirmar salud. En una base nueva, ejecutar una vez `bash scripts/sat.sh`. El script recibe stock y consume unidades, así que solo debe ejecutarse en el laboratorio. Para repetir toda la verificación aislada, usar `./scripts/verify-release-lab.ps1 -Image smart-inventory-final-lab:verified`.

| Tiempo | Pantalla y explicación |
|---|---|
| 0:00–0:50 | README y backlog. Mostrar la arquitectura en capas y los límites de inventario y pedido. |
| 0:50–2:05 | Swagger y SAT-0/1. Recibir stock, repetir con la misma clave y consultar saldos. |
| 2:05–3:30 | SAT-3/4/5 y el IT de concurrencia. Explicar cómo FEFO excluye vencidos y cómo se evita reservar dos veces. |
| 3:30–4:40 | SAT-6/7/8. Mostrar sugerencia y dashboard. Separar el estado de reserva del estado de inventario del pedido. |
| 4:40–6:10 | RabbitMQ, Outbox y runbook. Usar el registro de SAT-9 y el IT de DLQ para mostrar caída, reintentos, replay y reconciliación. |
| 6:10–7:25 | OpenAPI y Maven. Enseñar el contrato de recepción, pruebas y alcance de JaCoCo. |
| 7:25–8:45 | CI histórica y política del candidato. Mostrar staging, DAST y el estado del gate de imagen. |
| 8:45–10:00 | Jaeger, métricas Prometheus y Alertmanager. Seguir la recepción y diferenciar alertas reales y sintéticas. |
| 10:00–11:30 | Mostrar el antes y después del rollback, el p95 de la carga controlada y la decisión del ADR 0004. |

Si falla la demo en vivo, seguir el mismo orden con [el índice de evidencias](evidencias-finales/INDICE.md) y los registros originales. La demo alternativa usa el SAT, las trazas y el rollback ya observados.

- ¿Por qué Outbox evita perder un evento entre commit y publicación? ¿Por qué aún puede haber duplicados?
- ¿Por qué FEFO usa bloqueo pesimista? ¿Cómo se verifica la no sobreasignación?
- ¿Por qué GitHub Actions y no Jenkins/Argo CD en este laboratorio?
- ¿Qué demuestra la prueba k6 y qué **no** demuestra?
- ¿Qué diferencia hay entre bloqueo de un smoke test y rollback real?

**Recomendación:** si se graba la demo, vincular aquí el video real y fecha de grabación; no reemplazar con un enlace ficticio.
