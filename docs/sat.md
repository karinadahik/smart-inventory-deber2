# Guion SAT — aceptación del sistema

**Precondición.** Preparar una base descartable por ejecución. `scripts/sat.sh` automatiza SAT-1 a SAT-8. El registro de [14 comprobaciones PASS](sprint-3/capturas/E05_SAT_14PASS.png) corresponde a una versión histórica del script.

El 3 de diciembre de 2026, el SAT actualizado produjo [19 comprobaciones PASS en un laboratorio aislado](sprint-4/resultados/SAT1-8_laboratorio.txt), con PostgreSQL, RabbitMQ y el JAR de la rama local. El registro incluye la asignación FEFO exacta, el saldo intacto ante stock insuficiente, la reserva de esta corrida en el dashboard y la creación de una nueva sugerencia.

La nueva ejecución del mismo día produjo [20 comprobaciones PASS](sprint-4/resultados/SAT1-8_resiliencia_laboratorio.txt). Verificó el incremento de 35 unidades reservadas, su reflejo en el inventario del dashboard y el hito `STOCK_RESERVED` para el destino de la reserva.

La ejecución de la fase de release añadió SAT-0 y obtuvo [25 comprobaciones PASS](sprint-4/resultados/fase3-local/sat.txt). Registra la recepción mediante `POST /api/v1/inventory/receipts`, repite la solicitud con la misma clave, comprueba un solo aumento de diez unidades y verifica la proyección en el dashboard. La prueba anterior de ajuste directo de existencias se conserva como comprobación de integración independiente.

## Preparación del laboratorio

Con los puertos de Compose disponibles, elegir un nombre de proyecto nuevo y usar Bash desde el repositorio:

```bash
SPRING_FLYWAY_LOCATIONS=classpath:db/migration,classpath:db/lab \
  docker compose -p smart-inventory-sat-01 up -d --build postgres rabbitmq app
curl -fsS http://localhost:8080/actuator/health
bash scripts/sat.sh
```

Esperar a que la salud indique `UP` antes del SAT. V9000 solo se habilita para laboratorio y exige los saldos originales de la semilla y ausencia de reservas. Calcula las fechas respecto del día UTC de arranque y mantiene un lote vencido. El SAT consume stock y aprueba una sugerencia. Para repetirlo, usar otra base descartable con otro nombre de proyecto y puertos libres. No reutilizar la base de otro entorno.

**Responsable registrado:** para SAT-1 a SAT-8 se consigna el **rol equipo de desarrollo / ejecutor de CI**, no un nombre personal porque no existe asignación nominativa acreditada. SAT-9 cuenta con ejecución manual documentada y SAT-10 con un [ensayo de carga ligera](sprint-4/resultados/ANALISIS_K6.md).

| ID | Historia | Paso | Resultado esperado | Observado / evidencia | Responsable (rol) |
|---|---|---|---|---|---|
| SAT-1 | US-01 | Consultar inventario de SKU-1001 en BOD-UIO | 200; página con lotes y cantidades coherentes | **Histórico:** PASS HTTP 200. **Nuevas aserciones:** página, SKU, ubicación, lote y coherencia de cantidades; verificadas en el [ensayo del candidato](DEMO_FINAL_10_12_MIN.md#resultado-observado-del-ensayo-del-4-de-diciembre-de-2026). | Equipo de desarrollo / CI |
| SAT-2 | Seguridad | Sin `X-Api-Key` / scope insuficiente | 401 / 403 con error documentado | **PASS 401 y 403**; el script no verifica el `Content-Type` de ambas respuestas | Equipo de desarrollo / CI |
| SAT-3 | US-02 | Reservar 35 u. de SKU-1001 | 201, asignación FEFO L-B antes que L-A, excluye vencidos | **Histórico:** PASS HTTP 201. El script actualizado exige 30 de L-B y 5 de L-A. | Equipo de desarrollo / CI |
| SAT-4 | US-02 | Repetir la petición con misma clave | 200, replay, mismo ID, sin duplicar reserva | **Histórico:** PASS 200 y mismo `reservationId`. **Nuevas aserciones:** ID no vacío, cabecera `Idempotent-Replay: true` y saldo reservado por lote sin cambios; verificadas en el [ensayo del candidato](DEMO_FINAL_10_12_MIN.md#resultado-observado-del-ensayo-del-4-de-diciembre-de-2026). | Equipo de desarrollo / CI |
| SAT-5 | US-02 | Reservar 99 999 u. | 409 y stock intacto | **PASS HTTP 409 y `INSUFFICIENT_STOCK`**; el script no comprueba saldo posterior | Equipo de desarrollo / CI |
| SAT-6 | US-04 | Consultar dashboard tras reservar (≤15 s) | Fila actualizada y `lastUpdatedAt`, `processingDelayMs`, `stale=false` | **Histórico:** presencia de SKU-1001. El script actualizado comprueba el ID y estado de la reserva de esta corrida, la demora y la frescura. | Equipo de desarrollo / CI |
| SAT-7 | US-03 | Reserva SKU-2002 y consultar sugerencias | Reserva 201 y una sugerencia OPEN | **Histórico:** una sugerencia OPEN. El script actualizado exige 201. El redelivery se comprueba por separado en `MessagingFlowIT`. | Equipo de desarrollo / CI |
| SAT-8 | US-03 | Aprobar dos veces | 200 primera, 409 segunda | **PASS 200 y 409** | Equipo de desarrollo / CI |
| SAT-9 | Disponibilidad | Detener RabbitMQ; reservar y restablecer broker | 201 y evento Outbox entregado tras recuperación | **PASS (laboratorio, 26-11-2026)**: reserva HTTP 201; evento pendiente durante la caída; publicación 1/1, consumidores 2/2 y dashboard 1/1 tras recuperación. [Evidencia](sprint-4/resultados/SAT9_ejecucion.txt) | Equipo de desarrollo / ejecución manual |
| SAT-10 | Rendimiento | [Medición separada de consulta y reserva](sprint-4/resultados/ANALISIS_K6.md#medición-controlada-de-consultas-y-reservas) | p95 de consulta < 200 ms; reserva < 400 ms | **PASS de carga ligera local**: 30 consultas 200 (p95 7,63 ms) y 30 reservas 201 (p95 31,56 ms). | Ejecución en laboratorio aislado |

## Interpretación de resultados

- **14 PASS** corresponde a las aserciones de la versión histórica del script SAT-1 a SAT-8.
- Ejecutar SAT-4 en un entorno aislado, sin operaciones concurrentes sobre el SKU de prueba, para atribuir cualquier cambio de saldo al replay.
- Los resultados existentes de CI confirman que el script configurado se ejecutó con éxito, sin ampliar su cobertura declarativa.
- SAT-9 y SAT-10 tienen registros separados. El resultado de SAT-10 cubre la carga ligera local documentada.

## Protocolo de ensayo de DLQ

1. Con autorización, levantar una instancia aislada y verificar que `inventory.dlq` esté vacía. Registrar el SHA y la política de reintentos.
2. Enviar a una sola cola consumidora un evento sintético con ID único y un payload que falle durante el procesamiento, antes de escribir datos de negocio. Observar los intentos y el rechazo final.
3. Confirmar una entrada para ese ID en `inventory.dlq` y guardar los logs sanitizados y la captura de la cola. Conservar el mensaje para inspección durante el ensayo.
