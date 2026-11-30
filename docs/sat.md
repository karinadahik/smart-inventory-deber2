# Guion SAT — aceptación del sistema

**Precondición:** `docker compose up -d --build` con datos semilla adecuados a la fecha de ejecución. `scripts/sat.sh` automatiza los escenarios SAT-1 a SAT-8 y valida determinados códigos y valores; **no valida por sí solo todos los subcriterios descritos**. Evidencia disponible: [14 comprobaciones PASS](sprint-3/capturas/E05_SAT_14PASS.png) y trabajos SAT de GitHub Actions.

**Responsable registrado:** para SAT-1 a SAT-8 se consigna el **rol equipo de desarrollo / ejecutor de CI**, no un nombre personal porque no existe asignación nominativa acreditada. SAT-9 cuenta con ejecución manual documentada; SAT-10 continúa pendiente.

| ID | Historia | Paso | Resultado esperado | Observado / evidencia | Responsable (rol) |
|---|---|---|---|---|---|
| SAT-1 | US-01 | Consultar inventario de SKU-1001 en BOD-UIO | 200; página con lotes y cantidades coherentes | **Histórico:** PASS HTTP 200. **Nuevas aserciones:** página, SKU, ubicación, lote y coherencia de cantidades; ejecución integral pendiente. | Equipo de desarrollo / CI |
| SAT-2 | Seguridad | Sin `X-Api-Key` / scope insuficiente | 401 / 403 con error documentado | **PASS 401 y 403**; el script no verifica el `Content-Type` de ambas respuestas | Equipo de desarrollo / CI |
| SAT-3 | US-02 | Reservar 35 u. de SKU-1001 | 201, asignación FEFO L-B antes que L-A, excluye vencidos | **PASS HTTP 201**; el script no inspecciona lotes asignados (FEFO respaldado además por test unitario) | Equipo de desarrollo / CI |
| SAT-4 | US-02 | Repetir la petición con misma clave | 200, replay, mismo ID, sin duplicar reserva | **Histórico:** PASS 200 y mismo `reservationId`. **Nuevas aserciones:** ID no vacío, cabecera `Idempotent-Replay: true` y saldo reservado por lote sin cambios; ejecución integral pendiente. | Equipo de desarrollo / CI |
| SAT-5 | US-02 | Reservar 99 999 u. | 409 y stock intacto | **PASS HTTP 409 y `INSUFFICIENT_STOCK`**; el script no comprueba saldo posterior | Equipo de desarrollo / CI |
| SAT-6 | US-04 | Consultar dashboard tras reservar (≤15 s) | Fila actualizada y `lastUpdatedAt`, `processingDelayMs`, `stale=false` | **PASS presencia de SKU-1001**; no comprueba los tres campos ni `stale=false` | Equipo de desarrollo / CI |
| SAT-7 | US-03 | Reserva SKU-2002 y consultar sugerencias | Única sugerencia OPEN y duplicados sin efecto | **PASS sugerencia OPEN y cardinalidad 1**; script permite 201/409 de la reserva, sin reinyectar duplicados | Equipo de desarrollo / CI |
| SAT-8 | US-03 | Aprobar dos veces | 200 primera, 409 segunda | **PASS 200 y 409** | Equipo de desarrollo / CI |
| SAT-9 | Disponibilidad | Detener RabbitMQ; reservar y restablecer broker | 201 y evento Outbox entregado tras recuperación | **PASS (laboratorio, 26-11-2026)**: reserva HTTP 201; evento pendiente durante la caída; publicación 1/1, consumidores 2/2 y dashboard 1/1 tras recuperación. [Evidencia](sprint-4/resultados/SAT9_ejecucion.txt) | Equipo de desarrollo / ejecución manual |
| SAT-10 | Rendimiento | [Medición separada de consulta y reserva](sprint-4/resultados/ANALISIS_K6.md#medición-pendiente-de-reservas) | p95 de consulta < 200 ms; reserva < 400 ms | **NO EJECUTADO integralmente**: se midió solo GET con k6 (2 VUs, 30 s; p95 18,73 ms) | Pendiente de asignar |

## Interpretación de resultados

- **14 PASS** corresponde a las aserciones de la versión histórica del script SAT-1 a SAT-8.
- Ejecutar SAT-4 en un entorno aislado, sin operaciones concurrentes sobre el SKU de prueba, para atribuir cualquier cambio de saldo al replay.
- Los resultados existentes de CI confirman que el script configurado se ejecutó con éxito, sin ampliar su cobertura declarativa.
- SAT-9 está verificado en laboratorio; SAT-10 sigue pendiente hasta obtener evidencia real. No inventar un resultado.
- Para ejecutar FEFO después del **1 de diciembre de 2026**, revisar la semilla con fechas fijas (`V2__seed_demo.sql`). No modificar `V2` aplicada; utilizar una base de prueba nueva o migración posterior controlada.

## Ensayo pendiente de DLQ

1. Con autorización, levantar una instancia aislada y verificar que `inventory.dlq` esté vacía. Registrar el SHA y la política de reintentos.
2. Enviar a una sola cola consumidora un evento sintético con ID único y un payload que falle durante el procesamiento, antes de escribir datos de negocio. Observar los intentos y el rechazo final.
3. Confirmar una entrada para ese ID en `inventory.dlq` y guardar los logs sanitizados y la captura de la cola. Conservar el mensaje para inspección durante el ensayo.
