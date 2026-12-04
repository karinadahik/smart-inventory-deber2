# Demostración final de Smart Inventory · 11:30

Corte evaluable `0a35e1717c7f56ab9ec331c2e016d9d254654fa2`. El recorrido en vivo usa consultas de solo lectura. La recepción, la reserva y los fallos se explican con registros de ensayos anteriores.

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

## Orden de presentación

| Tiempo | Pantalla y explicación | Alternativa |
|---|---|---|
| 0:00–0:50 | README y backlog. Java 21, cuatro historias y el recorrido de inventario. | [Backlog](BACKLOG_TRAZABILIDAD.md) |
| 0:50–2:15 | Swagger y los dos primeros GET. Explicar físico, reservado, disponible y cómo el identificador del error facilita buscar la petición. | [HTTP 200 de inventario](evidencias-finales/capturas/C_Inventario_HTTP_200.png) y [OpenAPI](../openapi/openapi.yaml) |
| 2:15–3:40 | SAT-0/3/4/5. Mostrar una recepción, FEFO y la repetición segura con la misma clave. | [SAT y resultados](sat.md) |
| 3:40–4:45 | Tercer GET y SAT-6/7/8. Enseñar frescura de datos y separar estado de reserva de estado del pedido. | [Índice de capturas](evidencias-finales/INDICE.md) |
| 4:45–6:10 | RabbitMQ y Outbox. Explicar la caída del broker, el mensaje en DLQ, la recuperación y la reconciliación mediante el ensayo registrado. | [Resultados del ensayo](sprint-4/resultados/cierre-tecnico/RESUMEN.md) y [runbook](runbook.md) |
| 6:10–7:25 | 47 pruebas, alcance de JaCoCo y controles de la imagen. | [Índice de evidencias](evidencias-finales/INDICE.md) |
| 7:25–8:45 | Checks del PR, SAT/DAST en staging y Trivy por digest. Mostrar qué aprobación falta para promover. | [CI del corte](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47211739765) y [estado de continuación](ESTADO_CONTINUACION.md) |
| 8:45–10:00 | Prometheus, Grafana y Jaeger. Seguir la recepción hasta el consumidor en la evidencia guardada. Explicar el aviso recibido en Actions. | [Evidencias de operación](evidencias-finales/INDICE.md) |
| 10:00–11:30 | Mostrar p95 del ensayo ligero, el rollback con base conservada y los pendientes de publicación. | [Rendimiento](sprint-4/resultados/ANALISIS_K6.md) y [entrega](ENTREGA_FINAL.md) |
