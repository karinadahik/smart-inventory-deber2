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

### Verificación remota del candidato

- [Commit f4e3c0f](https://github.com/karinadahik/smart-inventory-deber2/commit/f4e3c0fee08a47cc3d3b878d3d818e362f00cc36) y [PR #15](https://github.com/karinadahik/smart-inventory-deber2/pull/15).
- [Ejecución de Actions del PR](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47143356608). Resultado: éxito para el commit de cabecera `f4e3c0f`. El workflow construyó la revisión sintética del PR con referencia `sha-7caff1b94a15`.
- [CodeQL y política SARIF](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47143356608/job/144384590438), [Trivy SCA](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47143356608/job/144384589693), [Gitleaks](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47143356608/job/144384590403) y [reportes de pruebas](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47143356608/artifacts/15745751225).
- [Empaquetado, Trivy de imagen y comprobación estática VEX](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47143356608/job/144386409116), [SBOM CycloneDX](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47143356608/artifacts/15744204246) e [imagen escaneada del PR](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47143356608/artifacts/15745134250). El hash de configuración local del runner fue `sha256:586009d30dbb684d356fb4810d38836b8842f2d0fc951dc9adc20580671670d4`. GitHub Actions no publicó la imagen en GHCR para este evento.
- [Staging temporal, SAT y DAST pasivo](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47143356608/job/144388526914) y [reportes de validación](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47143356608/artifacts/15747190283). Pasaron 25 aserciones SAT. ZAP pasivo registró 120 PASS, 0 WARN y 0 FAIL. Los jobs de `main` y release se omitieron por el evento.
- Los [resultados locales con y sin VEX](../sprint-4/CANDIDATO_FINAL.md) conservan los dos hallazgos críticos. El gate remoto pasó en la imagen del PR con VEX configurado. Trivy informó supresiones de forma agregada, sin identificar los CVE suprimidos en ese log. La correspondencia entre el VEX y un digest publicado en GHCR queda por verificar.


### Capturas remotas del 3 de diciembre de 2026

Cierre del Sprint 4. Se comprobó en Actions que la ejecución **#38 / 47143356608** era la única del evento `pull_request` para la rama y correspondía a la cabecera `f4e3c0f`. Se guardó el formato JPEG original del navegador. Las referencias numéricas corresponden a la [auditoría final](../AUDITORIA_FINAL.md).

| ID y archivo | Criterio y sprint | Fuente y referencia | Qué muestra y limitaciones |
|---|---|---|---|
| [GH01 · GH01_pull_request.jpg](github/GH01_pull_request.jpg) | 1.12, 5.01, 5.07 · Sprint 4 | [PR #15](https://github.com/karinadahik/smart-inventory-deber2/pull/15) · `f4e3c0f` | Título, PR abierto y rama de origen hacia `main`. La vista del PR indicaba «No reviews». |
| [GH02 · GH02_checks_aprobados.jpg](github/GH02_checks_aprobados.jpg) | 5.01 · Sprint 4 | [Checks del PR #15](https://github.com/karinadahik/smart-inventory-deber2/pull/15/checks) · #38 | Checks del PR, resultado adicional de Code scanning y jobs omitidos. La vista no acredita configuración de checks obligatorios. |
| [GH03 · GH03_pipeline_ci.jpg](github/GH03_pipeline_ci.jpg) | 5.01, 5.11 · Sprint 4 | [Actions](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47143356608) · #38 | Diagrama y estado general. El éxito corresponde al PR. |
| [GH04 · GH04_gitleaks.jpg](github/GH04_gitleaks.jpg) | 5.04, 7.05 · Sprint 4 | [secrets-scan](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47143356608/job/144384590403) · #38 | Job aprobado. El detalle requiere el log o el SARIF. |
| [GH05 · GH05_maven_tests.jpg](github/GH05_maven_tests.jpg) | 5.02, 5.03 · Sprint 4 | [build-test](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47143356608/job/144384590732) · #38 | Pasos aprobados de Checkstyle y pruebas. La captura no muestra los totales separados de Surefire y Failsafe. |
| [GH06 · GH06_codeql.jpg](github/GH06_codeql.jpg) | 5.05 · Sprint 4 | [sast](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47143356608/job/144384590438) · #38 | Análisis CodeQL y paso de política aprobados. La captura no muestra el contenido de SARIF. |
| [GH07 · GH07_sca_trivy.jpg](github/GH07_sca_trivy.jpg) | 5.05 · Sprint 4 | [sca](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47143356608/job/144384589693) · #38 | Job de dependencias y paso Trivy exitosos. La captura no muestra el resumen por severidad. |
| [GH08 · GH08_image_scan_vex.jpg](github/GH08_image_scan_vex.jpg) | 1.10, 5.09, 5.10 · Sprint 4 | [package](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47143356608/job/144386409116) · #38 | Gate de imagen y comprobación estática VEX aprobados. El log informa supresiones agregadas. La correspondencia por CVE y digest en GHCR sigue pendiente. |
| [GH09 · GH09_sbom.jpg](github/GH09_sbom.jpg) | 5.09 · Sprint 4 | [SBOM CycloneDX](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47143356608/artifacts/15744204246) · #38 | Artefacto CycloneDX generado para `sha-7caff1b94a15`. El hash mostrado corresponde al artefacto de Actions. |
| [GH10 · GH10_staging_health.jpg](github/GH10_staging_health.jpg) | 5.11, 7.04 · Sprint 4 | [Staging temporal](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47143356608/job/144388526914) · #38 | Levantamiento, SAT y DAST aprobados. La vista no incluye el detalle de salud de cada servicio. |
| [GH11 · GH11_sat.png](github/GH11_sat.png) | 4.08, 4.09, 5.11 · Sprint 4 | [SAT del PR](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47143356608/job/144388526914) · #38 | 25 comprobaciones registradas. Corresponde al PR remoto, con fecha de captura sin verificar. |
| [GH12 · GH12_dast.png](github/GH12_dast.png) | 4.11, 5.11 · Sprint 4 | [DAST del PR](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47143356608/job/144388526914) · #38 | ZAP pasivo registró 120 PASS, 0 WARN y 0 FAIL. Fecha de captura sin verificar. |
| [GH13 · GH13_historial_git.jpg](github/GH13_historial_git.jpg) | 1.12, 5.07 · Sprint 4 | [Historial de la rama](https://github.com/karinadahik/smart-inventory-deber2/commits/feature/final-compliance-smart-inventory/) · `f4e3c0f` y antecesores | Evolución del candidato y cambios integrados; para el origen y destino del PR, consultar GH01. |
| [GH16 · GH16_releases.jpg](github/GH16_releases.jpg) | 5.12, 8.10 · publicación histórica | [Releases](https://github.com/karinadahik/smart-inventory-deber2/releases) · `v1.0.0`, `v1.0.1` y `v1.0.2` | Versiones publicadas. `v1.0.2` es la última publicada visible y corresponde a un corte anterior al candidato. |

**Capturas reutilizadas del Sprint 3.** [GH14 · E11_CI11_fallo.png](capturas/E11_CI11_fallo.png) es el fallo controlado de CI #11. [GH15 · E12_recuperacion.png](capturas/E12_recuperacion.png) es el éxito posterior de CI #12. Ambas corresponden al [PR histórico #3](https://github.com/karinadahik/smart-inventory-deber2/pull/3) y al criterio 5.01. La fecha exacta de toma no se conoce. Demuestran fallo y recuperación del pipeline; el rollback local del candidato está documentado por separado.

[Verificación del cierre local posterior al PR](../sprint-4/resultados/cierre-tecnico/RESUMEN.md). Incluye los reportes nuevos de SAT, ZAP, Prometheus, rollback y k6 vinculados al digest local.

[GH17 · Protección activa de main](github/GH17_proteccion_main.jpg) · 3 de diciembre de 2026 · criterio 5.06. Muestra el ruleset activo y sus reglas de revisión y checks. [Ruleset en GitHub](https://github.com/karinadahik/smart-inventory-deber2/rules/28676714).

[GH20 · Verificación del digest GHCR](github/GH20_digest_ghcr.jpg) · 3 de diciembre de 2026 · criterio 5.09. Muestra el job aprobado y los pasos de comparación. El digest completo y los resultados por CVE constan en el [informe verificado](../sprint-4/resultados/candidato-boot4/trivy-ghcr.txt).

### Detalle pendiente de captura

Guarda estas imágenes en `github/` cuando el resultado se pueda ver completo en tu sesión de GitHub. Usa el recorte de pantalla para dejar fuera datos de cuenta, valores de entorno, credenciales y cualquier otro dato privado.

| Nombre previsto | Pantalla y contenido |
|---|---|
| `GH04_gitleaks_detalle.png` | [secrets-scan](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47143356608/job/144384590403) → abre el paso Gitleaks y encuadra el resumen final. |
| `GH05_maven_detalle.png` | [build-test](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47143356608/job/144384590732) → abre Checkstyle y el paso Maven. Busca `Tests run:` y `BUILD SUCCESS`. Si hace falta usa una segunda toma para Failsafe. |
| `GH06_codeql_detalle.png` | [sast](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47143356608/job/144384590438) → abre **Gate CodeQL high severity findings** y muestra la decisión de política. |
| `GH07_sca_trivy_detalle.png` | [sca](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47143356608/job/144384589693) → abre el paso Trivy y muestra su resumen. |
| `GH08_image_scan_vex_detalle.png` | [package](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47143356608/job/144386409116) → abre **Verify VEX assumptions** e **Image scan**. Muestra la decisión del gate y el aviso de supresiones, con su alcance. |
| `GH10_staging_health_detalle.png` | [Job de staging](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47143356608/job/144388526914) → abre **Start temporary environment** y encuadra el arranque y los servicios saludables. |
| `GH18_production_approval.png` | [Repositorio](https://github.com/karinadahik/smart-inventory-deber2) → Settings → Environments → `production-approval`. Si está activo, muestra revisores requeridos y restricciones de ramas o tags. El criterio 5.12 sigue sin evidencia. |
| `GH19_revision_humana.png` | [Conversación del PR #15](https://github.com/karinadahik/smart-inventory-deber2/pull/15) → **Reviewers** y la revisión aprobada cuando exista. El criterio 5.07 sigue parcial. |
| `GH21_notificaciones_fallos.png` | Settings personales de GitHub → Notifications → System → Actions. Si se habilitó, muestra la opción de fallos con los datos personales fuera del recorte. El criterio 6.11 requiere además evidencia de recepción. |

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

El cierre académico conserva 29 capturas y añade el [comprobante de alerta interna](../sprint-4/resultados/candidato-boot4/pipeline-alert-proof.txt) y la [verificación de calidad](../sprint-4/resultados/candidato-boot4/calidad-verificada.txt).

Para la defensa, el CI del corte `bdb298d` acredita el digest indicado en el informe. Las comprobaciones adicionales de Problem Details se consultan en la suite de integración y en los checks del último commit del PR. [CI de referencia](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47206406125) · [PR #15](https://github.com/karinadahik/smart-inventory-deber2/pull/15).
