# Demostración final de Smart Inventory · 11:30

Corte técnico del ensayo `841548206c58ce7186f3cd377a0cf0167366ee1d`. La cabecera documental y sus checks están en el [PR #15](https://github.com/karinadahik/smart-inventory-deber2/pull/15/checks). El recorrido en vivo usa consultas de solo lectura. La recepción, la reserva y los fallos se explican con registros de ensayos anteriores.

## Preparación antes de presentar

En PowerShell, desde el repositorio, comprueba el corte y los puertos. Si hay algún puerto ocupado, usa el recorrido con capturas. Ejecuta Compose solo en un equipo de laboratorio con Docker y puertos libres.

```powershell
git rev-parse HEAD
Get-NetTCPConnection -State Listen -ErrorAction SilentlyContinue |
    Where-Object LocalPort -in 5432,5672,8080,9090,3000,15672,15692,16686
docker compose -p smart-inventory-demo -f docker-compose.yml -f docker-compose.tracing.yml config --quiet
docker compose -p smart-inventory-demo -f docker-compose.yml -f docker-compose.tracing.yml up -d --build
docker compose -p smart-inventory-demo -f docker-compose.yml -f docker-compose.tracing.yml ps
curl.exe -fsS http://localhost:8080/actuator/health
```

Espera `UP` antes de presentar. Abre Swagger en `http://localhost:8080/swagger-ui.html`, Prometheus en `http://localhost:9090/targets`, Grafana en `http://localhost:3000` y Jaeger en `http://localhost:16686`. Si un servicio falla, pasa a la evidencia enlazada en la fila correspondiente. Introduce la clave de demostración del perfil local cuando PowerShell la solicite. La entrada se oculta en la terminal.

```powershell
$demoKey = Read-Host "Clave de laboratorio" -MaskInput
Invoke-WebRequest -SkipHttpErrorCheck -Headers @{ "X-Api-Key" = $demoKey } -Uri "http://localhost:8080/api/v1/inventory?sku=SKU-1001&location=BOD-UIO" | Select-Object StatusCode, Headers, Content
Invoke-WebRequest -SkipHttpErrorCheck -Headers @{ "X-Api-Key" = $demoKey } -Uri "http://localhost:8080/api/v1/replenishment/suggestions?limit=0" | Select-Object StatusCode, Headers, Content
Invoke-WebRequest -SkipHttpErrorCheck -Headers @{ "X-Api-Key" = $demoKey } -Uri "http://localhost:8080/api/v1/dashboard/inventory" | Select-Object StatusCode, Headers, Content
Remove-Variable demoKey
```

Espera HTTP 200 con los saldos por lote, HTTP 400 con `application/problem+json`, `INVALID_PARAMETER` y `requestId`, y HTTP 200 con la proyección disponible. Una base recién iniciada puede tener la proyección vacía. Utiliza el SAT archivado para mostrar una proyección poblada.

## Ensayo previo en Docker aislado

Desde la raíz, antes de la defensa, ejecuta el ensayo con la imagen exacta. Crea su propia red y contenedores descartables con credenciales efímeras. El script escribe resultados bajo `target/si-release-*/`. El SAT modifica solo los datos semilla de esa base descartable. Durante la presentación usa los GET anteriores y muestra los registros de escritura y recuperación ya obtenidos.

```powershell
$image = 'ghcr.io/karinadahik/smart-inventory-deber2@sha256:85885e2da78ee33532ec22d3d2ea8643325fceac452c2a7b9dc5b3bf851bff0b'
docker pull $image
./scripts/verify-release-lab.ps1 -Image $image
```

En Prometheus, usa la consulta `up` y abre **Alerts** para señalar la continuidad del monitoreo. En Grafana, muestra el panel HTTP y el de colas. En Jaeger, busca el ID de traza registrado por el ensayo. Si el entorno en vivo carece de esa traza, abre el resultado archivado.

## Orden de presentación

| Tiempo | Pantalla y explicación | Alternativa |
|---|---|---|
| 0:00–0:50 | README, backlog y ADR 0001. «El almacén necesita saber cuánto puede prometer sin duplicar una reserva. HTTP atiende la consulta y PostgreSQL conserva los cambios. RabbitMQ distribuye eventos.» | [Backlog](BACKLOG_TRAZABILIDAD.md) |
| 0:50–2:15 | Swagger y los dos primeros GET. Explicar físico, reservado, disponible y cómo el identificador del error facilita buscar la petición. | [HTTP 200 de inventario](evidencias-finales/capturas/C_Inventario_HTTP_200.png) y [OpenAPI](../openapi/openapi.yaml) |
| 2:15–3:40 | SAT-0/3/4/5. «Recibir actualiza el lote una vez. FEFO toma primero lo que vence antes. Repetir una reserva con la misma clave devuelve la misma operación.» | [SAT y resultados](sat.md) |
| 3:40–4:45 | Tercer GET y SAT-6/7/8. Enseñar frescura de datos y separar estado de reserva de estado del pedido. | [Índice de capturas](evidencias-finales/INDICE.md) |
| 4:45–6:10 | RabbitMQ y Outbox. Explicar la caída del broker, el mensaje en DLQ, la recuperación y la reconciliación mediante el ensayo registrado. | [Resultados del ensayo](sprint-4/resultados/cierre-tecnico/RESUMEN.md) y [runbook](runbook.md) |
| 6:10–7:25 | 47 pruebas, alcance de JaCoCo y controles de la imagen. | [Índice de evidencias](evidencias-finales/INDICE.md) |
| 7:25–8:45 | Checks del PR, SAT/DAST en staging y Trivy por digest. Explicar la política de integración y aprobación del release. | [CI del corte](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47401316727) y [gobernanza y publicación](CIERRE_GITHUB.md) |
| 8:45–10:00 | Prometheus, Grafana y Jaeger. Seguir la recepción hasta el consumidor en la evidencia guardada. Explicar el aviso recibido en Actions y diferenciarlo de la entrega local de Alertmanager. | [Evidencias de operación](evidencias-finales/INDICE.md) |
| 10:00–11:30 | Mostrar el fallo controlado, el rollback con stock conservado y el p95 del ensayo ligero. «Recuperamos el servicio y comprobamos los datos.» | [Rendimiento](sprint-4/resultados/ANALISIS_K6.md) y [entrega](ENTREGA_FINAL.md) |

## Resultado observado del ensayo del 4 de diciembre de 2026

| Comprobación | Resultado observado |
|---|---|
| Arranque y SAT | Salud del artefacto estable y 25 aserciones SAT aprobadas. Recepción, repetición idempotente, reserva FEFO, saldo ante rechazo, dashboard y aprobación de reposición. |
| Trazabilidad y recuperación | Jaeger devolvió la traza de recepción `a55e624424480c4a7b0e01bd2cb3d1de`. Prometheus observó un reintento real y el dashboard aplicó la recepción una vez. La alerta DLQ llegó al receptor local. Promtool terminó en 0. |
| Seguridad | ZAP pasivo devolvió 0 en la red descartable. El resultado Trivy por digest pertenece al CI enlazado arriba. |
| Fallo y rollback | A las 14:27:39 (Ecuador), health bloqueó el candidato defectuoso. A las 14:27:44, la imagen estable volvió a quedar saludable. La consulta devolvió el mismo físico/reservado antes y después para los cuatro lotes: L-A 40/10, L-B 30/30, L-C 110/0 y L-OLD 20/0. |

Registro local generado por el ensayo: `target/si-release-8f9aa7da2c/rollback.txt` y `sat.txt` en el mismo directorio. Para la defensa sin Docker, usar el [fallo controlado](evidencias-finales/capturas/E11_CI11_fallo.png), la [recuperación del pipeline](evidencias-finales/capturas/E12_recuperacion.png), [Prometheus](evidencias-finales/capturas/E01_prometheus_api_rabbitmq_up.png), [Grafana](evidencias-finales/capturas/E02_dashboard_http_memoria.png) y [Jaeger](evidencias-finales/capturas/E07_jaeger_listado_trazas.png). El fallo del pipeline y el rollback del laboratorio son dos ensayos distintos.

## Preguntas del profesor

1. **¿Qué problema se resolvió?** El recorrido consulta inventario por lote, recibe stock y reserva sin sobreasignar. Reposición y dashboard consumen eventos.
2. **¿Por qué PostgreSQL y RabbitMQ?** PostgreSQL conserva la transacción de negocio. RabbitMQ desacopla el procesamiento posterior y admite reintentos y DLQ.
3. **¿Qué significa FEFO?** La estrategia toma primero el lote vigente de vencimiento más próximo. El bloqueo de filas en la transacción protege frente a concurrencia.
4. **¿Qué pasa al repetir una reserva?** La misma clave, identidad y cuerpo recuperan el resultado original. Reutilizar la clave con otro cuerpo devuelve 422.
5. **¿Qué garantiza Outbox?** El cambio de negocio y el registro de su evento se guardan juntos. La publicación se reintenta y la deduplicación del consumidor protege de entregas repetidas.
6. **¿Qué sucede si un mensaje sigue fallando?** La política distingue los errores reintentables y usa backoff. Tras agotar intentos, el mensaje queda en DLQ para inspección y reproceso controlado.
7. **¿Cómo se calcula una reposición?** Si el stock vigente disponible cae bajo el umbral del SKU, la regla sugiere completar hasta el objetivo. La base limita a una sugerencia abierta por SKU.
8. **¿Quién aprueba una sugerencia?** Una identidad con `replenishment:approve` cambia OPEN a APPROVED. El servicio registra quién y cuándo, y una segunda aprobación devuelve 409.
9. **¿Puede el dashboard estar atrasado?** Sí. Es una proyección asíncrona. `lastUpdatedAt`, `processingDelayMs` y `stale` muestran frescura, demora y antigüedad.
10. **¿Cómo se restringe el acceso?** `ApiKeyAuthFilter` valida la clave y el scope según método y ruta. Las pruebas verifican 401 y 403 y la API devuelve errores correlacionados.
11. **¿Qué aporta cada suite?** Unitarias prueban reglas, integración comprueba HTTP y dependencias reales descartables, contrato valida esquemas y SAT recorre el flujo de negocio.
12. **¿Qué demuestra JaCoCo?** La captura mide 23,55 % de líneas y 21,26 % de ramas en un corte histórico con 23 pruebas Surefire. Las integraciones de Failsafe quedan fuera de esa medición.
13. **¿Cómo se trató la vulnerabilidad?** El ADR 0004 explica VEX y la migración autorizada a Spring Boot 4. El CI valida la imagen por digest y conserva reportes Trivy con y sin VEX.
14. **¿Cómo se demuestra el rollback?** Un candidato de prueba sin health impide la promoción. El ensayo vuelve a la misma imagen estable y compara stock antes y después en la misma base.
15. **¿Qué controles habilitan la publicación de v1.1.0?** Un CI aprobado acredita controles automáticos. El ruleset y `production-approval` exigen aprobación del Pull Request y del release. El [estado del proyecto](ENTREGA_FINAL.md#estado-del-proyecto) registra su aplicación al candidato.
