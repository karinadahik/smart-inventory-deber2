# Evidencias finales de Smart Inventory

Deber 2 · `main` · `6161a9f4d9af61dba21d15d403139ed11492bf4d`

Las imágenes históricas se copiaron a la subcarpeta de capturas. Sus originales se conservan en los sprints. El registro SAT-9, el reporte JaCoCo y la ejecución de Actions se consultan en sus fuentes.

| Evidencia | Criterio de la rúbrica | Origen | Qué explicar y alcance |
|---|---|---|---|
| [Consulta real de inventario HTTP 200](capturas/C_Inventario_HTTP_200.png) | APIs y contratos | Captura C aportada para el cierre | La respuesta muestra HTTP 200 y cuatro lotes de SKU-1001 en BOD-UIO, con cantidades físicas, reservadas y disponibles. También muestra el contenedor saludable. La consulta es de solo lectura. |
| [Contrato OpenAPI](../../openapi/openapi.yaml), [salud de la API](capturas/E04_runtime_health.png) y [rate limiting](capturas/E14_rate_limiting.png) | APIs y contratos | Contrato del corte final y capturas históricas del Sprint 3 | El contrato documenta filtros, autenticación y errores. Las imágenes muestran salud y respuestas 429. |
| [RabbitMQ](capturas/E15_rabbitmq_health.png) y [registro SAT-9 de Outbox](../sprint-4/resultados/SAT9_ejecucion.txt) | Mensajería, pruebas y operación | Histórico, sprints 3 y 4 | Durante la caída quedó un evento pendiente en Outbox. Cuando volvió el broker, se publicó y dos consumidores lo procesaron. Queda pendiente el ensayo específico de DLQ. |
| [SAT con 14 PASS](capturas/E05_SAT_14PASS.png) | Pruebas y aceptación | Histórico, Sprint 3 | Los 14 PASS corresponden a aserciones del script histórico. Los nuevos controles de SAT-1 y SAT-4 se ejecutaron después en la CI final. |
| [Captura B de JaCoCo](capturas/B_JaCoCo_Surefire_total.png) | Pruebas y calidad | Medición local de cierre | Surefire ejecutó 23 pruebas. Cobertura de 23,55 % de líneas (114/484) y 21,26 % de ramas (27/127). Failsafe quedó fuera de esta medición. La captura muestra el 20 % de instrucciones y el 21 % de ramas. El 23,55 % de líneas se calcula a partir de 370 líneas sin cubrir de 484. |
| [OWASP ZAP después de la mitigación](capturas/E08_ZAP_despues.png) | CI/CD y DevSecOps | Histórico, Sprint 3 | ZAP pasivo registró 120 PASS, 0 WARN y 0 FAIL en ese ensayo de staging. La evidencia se limita al escaneo pasivo. |
| [Fallo controlado](capturas/E11_CI11_fallo.png) → [recuperación](capturas/E12_recuperacion.png) | CI/CD y DevSecOps | Histórico, Sprint 3 | El smoke test detuvo la validación y el pipeline volvió a pasar después de restaurar el chequeo. Queda pendiente el rollback de un despliegue persistente. |
| [Prometheus](capturas/E01_prometheus_api_rabbitmq_up.png) → [Grafana](capturas/E02_dashboard_http_memoria.png) | Observabilidad y operación | Histórico, Sprint 4 | Prometheus recoge métricas de la aplicación y RabbitMQ. Grafana muestra HTTP y memoria JVM. Las capturas acreditan recolección y visualización. |
| [Jaeger](capturas/E07_jaeger_listado_trazas.png) | Observabilidad y operación | Histórico, Sprint 4 | Jaeger recibió trazas de la aplicación. El detalle de una traza correlacionada hasta el consumidor sigue pendiente. |
| [Captura A de la CI final](capturas/A_CI_final_6161a9f4.png) y [ejecución 46380311263](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/46380311263) | CI/CD, pruebas y versiones | Actual, `main` en `6161a9f4` | Siete jobs aplicables aprobados, incluidos staging temporal y SAT/DAST. La pantalla de Actions es la fuente para el SHA y los checks. |

## Recorrido de 11 minutos y 30 segundos

Para el candidato local posterior al commit indicado arriba, usar el [guion actualizado](../DEMO_FINAL_10_12_MIN.md#recorrido-actualizado-del-candidato-local-1130) y la [auditoría final](../AUDITORIA_FINAL.md). Las capturas A, B y C y las diez imágenes históricas se conservan con el alcance original. El [índice del candidato final](../sprint-4/CANDIDATO_FINAL.md) identifica fecha, digest, comando, entorno, resultado y archivo de cada nueva evidencia. La [verificación de la fase anterior](../sprint-4/VERIFICACION_RELEASE_LOCAL.md) se conserva por separado.

| Tiempo | Pantallas en orden | Qué decir |
|---|---|---|
| 0:00–0:50 | [README](../../README.md) → [backlog](../BACKLOG_TRAZABILIDAD.md) | Smart Inventory permite consultar existencias, reservar lotes y actualizar un dashboard. |
| 0:50–2:20 | OpenAPI → [captura C del GET 200](capturas/C_Inventario_HTTP_200.png) → rate limiting. | Mostrar SKU y ubicación. Explicar stock físico, reservado y disponible. El 429 indica que se superó el límite de peticiones. |
| 2:20–3:50 | [ADR de FEFO](../adr/0002-fefo-con-bloqueo-pesimista.md) → RabbitMQ → primera mitad de SAT-9 | FEFO elige los lotes que vencen primero. Outbox guarda el evento junto con la reserva y permite publicarlo cuando el broker esté disponible. |
| 3:50–5:15 | SAT con 14 PASS → [captura B de JaCoCo](capturas/B_JaCoCo_Surefire_total.png), fila Total | Identificar el SAT histórico y explicar cuánto código recorrieron las 23 pruebas de Surefire. |
| 5:15–6:50 | ZAP → fallo controlado → recuperación | El escáner revisó respuestas de staging. El smoke test falló deliberadamente y detuvo el pipeline. |
| 6:50–8:10 | Prometheus → Grafana | Mostrar de dónde vienen las métricas y cómo leer el panel HTTP y memoria. |
| 8:10–8:55 | [Resultado k6](../sprint-4/resultados/ANALISIS_K6.md) | En la prueba ligera de lectura, el 95 % de respuestas tardó hasta 18,73 ms. La medición de reservas sigue pendiente. |
| 8:55–10:10 | Jaeger → final de SAT-9 → [runbook](../runbook.md) | Mostrar el listado de trazas y explicar cómo se comprobó que los dos consumidores procesaron el evento cuando volvió RabbitMQ. |
| 10:10–11:30 | [Captura A de la CI final](capturas/A_CI_final_6161a9f4.png) → commit de `main` | Mostrar el SHA, los checks aprobados y el alcance del ZIP entregado. |
