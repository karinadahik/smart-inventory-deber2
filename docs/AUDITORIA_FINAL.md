# Auditoría final de Smart Inventory

Corte de referencia: 6161a9f4. Evaluación de la rama local feature/final-compliance-smart-inventory. Una fila equivale a una de las 100 comprobaciones originales. COMPLETO indica evidencia ajustada al alcance; PARCIAL conserva el límite indicado; NO VERIFICADO registra falta de prueba; FALTANTE indica un control ausente; NO APLICA requiere justificación.

Fuentes: [verificación local](sprint-4/VERIFICACION_RELEASE_LOCAL.md), [resiliencia](CALIDAD_Y_LIMITACIONES.md), [SAT](sat.md), [backlog](BACKLOG_TRAZABILIDAD.md), [política](security/POLITICA_Y_GATES.md) y [evidencias finales](evidencias-finales/INDICE.md). Las comprobaciones remotas mantienen su propio límite.

## Requisitos y trazabilidad

| ID | Requisito | Estado anterior | Estado actual | Evidencia | Pendiente |
|---|---|---|---|---|---|
| 1.01 | Problema y alcance | COMPLETO | COMPLETO | README | — |
| 1.02 | Historias y criterios | COMPLETO | COMPLETO | Backlog y SAT | — |
| 1.03 | Backlog priorizado | COMPLETO | COMPLETO | Backlog | — |
| 1.04 | Consulta y saldos | COMPLETO | COMPLETO | SAT-1 | — |
| 1.05 | Reserva FEFO e integridad | COMPLETO | COMPLETO | IT y SAT-3/4/5 | — |
| 1.06 | Riesgo, sugerencia, consulta y aprobación | COMPLETO | COMPLETO | SAT-7/8 | — |
| 1.07 | Integridad y mantenibilidad | COMPLETO | COMPLETO | IT y ADR 0001/0002 | — |
| 1.08 | Filtros restantes y redelivery | PARCIAL | COMPLETO | IT | — |
| 1.09 | Dashboard, pedido y frescura | PARCIAL | COMPLETO | SAT-6 e IT | — |
| 1.10 | NFR de seguridad, disponibilidad y rendimiento | PARCIAL | PARCIAL | IT, k6 y escáneres | El gate de imagen sigue bloqueante |
| 1.11 | Desglose en tareas | FALTANTE | COMPLETO | Backlog final | Registro histórico de tareas aparte |
| 1.12 | Trazabilidad completa | PARCIAL | PARCIAL | Backlog final y PR #14 | Revisión humana del candidato actual |

## APIs y contratos

| ID | Requisito | Estado anterior | Estado actual | Evidencia | Pendiente |
|---|---|---|---|---|---|
| 2.01 | GET inventario | COMPLETO | COMPLETO | SAT-1 e IT | — |
| 2.02 | POST reservas | COMPLETO | COMPLETO | SAT-3/4/5 | — |
| 2.03 | GET sugerencias | COMPLETO | COMPLETO | SAT-7 | — |
| 2.04 | POST aprobación | COMPLETO | COMPLETO | SAT-8 | — |
| 2.05 | Esquemas y Swagger | PARCIAL | PARCIAL | OpenAPI y contrato real de stock | Ampliar validación de todos los payloads |
| 2.06 | Autenticación y scopes | COMPLETO | COMPLETO | SAT-2 y matriz HTTP | — |
| 2.07 | Idempotencia y conflicto | COMPLETO | COMPLETO | SAT-4 e IT | — |
| 2.08 | Filtros, límites, orden y vacío | PARCIAL | COMPLETO | ReservationFlowIT | — |
| 2.09 | Códigos y Problem Details | PARCIAL | PARCIAL | IT 400/422/503 y 406 | Respuesta 5xx completa en todas las rutas |
| 2.10 | Dos algoritmos y ráfagas | COMPLETO | COMPLETO | RateLimiterComparisonTest | — |
| 2.11 | 429 y cabeceras | COMPLETO | COMPLETO | Pruebas y Prometheus | — |
| 2.12 | Medición de falsos bloqueos | FALTANTE | COMPLETO | ADR 0003 | — |
| 2.13 | Evolución de contratos | PARCIAL | PARCIAL | OpenApiCompatibilityTest y esquemas v1 | Compatibilidad automática de eventos entre versiones |
| 2.14 | 202 y circuit breaker condicionales | NO APLICA | NO APLICA | README y ADR 0001 | Escritura confirmada y broker desacoplado |

## Mensajería y patrones

| ID | Requisito | Estado anterior | Estado actual | Evidencia | Pendiente |
|---|---|---|---|---|---|
| 3.01 | Exchange, routing, colas y bindings | COMPLETO | COMPLETO | RabbitConfig e IT | — |
| 3.02 | Productor y consumidores de reservas | COMPLETO | COMPLETO | MessagingFlowIT | — |
| 3.03 | Envelope y esquemas versionados | COMPLETO | COMPLETO | docs/events e IT | — |
| 3.04 | Outbox transaccional y recuperación | COMPLETO | COMPLETO | MessagingFlowIT | — |
| 3.05 | Eventos externos de sugerencia | PARCIAL | COMPLETO | Recepción en cola de integración ante broker real | Se comprueba la frontera de entrega |
| 3.06 | Deduplicación de consumidor | PARCIAL | COMPLETO | MessagingFlowIT | — |
| 3.07 | Strategy | COMPLETO | COMPLETO | ADR 0002/0003 y unitarias | — |
| 3.08 | Unidad de trabajo, SRP e interfaces pequeñas | COMPLETO | COMPLETO | ADR 0001 y pruebas transaccionales | — |
| 3.09 | Adapter, Repository y puertos | PARCIAL | PARCIAL | ADR 0001 | JDBC directo y separación hexagonal parcial |
| 3.10 | OCP, LSP y DIP | PARCIAL | PARCIAL | ADR 0001/0002/0003 | DIP limitado a políticas |
| 3.11 | Concurrencia y timeout de publicación | COMPLETO | COMPLETO | MessagingFlowIT | — |
| 3.12 | Ack/nack, reintentos, timeout y jitter | PARCIAL | COMPLETO | MessagingFlowIT y ListenerRetryPolicyTest | — |
| 3.13 | DLQ, retención e inspección/reproceso | PARCIAL | COMPLETO | MessagingFlowIT y runbook | El TTL se inspecciona por configuración; reproceso ensayado |

## Pruebas y aceptación

| ID | Requisito | Estado anterior | Estado actual | Evidencia | Pendiente |
|---|---|---|---|---|---|
| 4.01 | FEFO y casos límite | COMPLETO | COMPLETO | FefoAllocationPolicyTest | — |
| 4.02 | Regla de reposición | COMPLETO | COMPLETO | ReorderPointRuleTest | — |
| 4.03 | Commit y rollback de datos | COMPLETO | COMPLETO | ReservationFlowIT | — |
| 4.04 | Concurrencia y replay | COMPLETO | COMPLETO | ReservationFlowIT | — |
| 4.05 | Validaciones y transiciones | PARCIAL | COMPLETO | IT y SAT-8 | — |
| 4.06 | Integración HTTP, BD y broker | PARCIAL | COMPLETO | SAT e IT | — |
| 4.07 | Contrato de mensajes y HTTP | PARCIAL | PARCIAL | PayloadSchemas e IT | Cobertura de contrato HTTP incompleta en algunas operaciones |
| 4.08 | Guion, pasos y resultados SAT | COMPLETO | COMPLETO | Guion y registro final | — |
| 4.09 | Recepción, reserva, reposición y dashboard | PARCIAL | COMPLETO | SAT-0/3/6/7/8 | — |
| 4.10 | Fallos de DB y consumidor | NO VERIFICADO | COMPLETO | MessagingFlowIT | — |
| 4.11 | Pruebas HTTP y DAST | PARCIAL | PARCIAL | IT autenticado y ZAP pasivo | ZAP pasivo no autenticado; alcance de entrada e inyección acotado |
| 4.12 | p95 de reserva | FALTANTE | COMPLETO | k6 del candidato 3efc9e75, p95 37,92 ms sobre 30 reservas HTTP 201 | La muestra acredita únicamente carga ligera |
| 4.13 | Agotamiento de reintentos y DLQ | FALTANTE | COMPLETO | MessagingFlowIT | — |

## CI/CD y DevSecOps

| ID | Requisito | Estado anterior | Estado actual | Evidencia | Pendiente |
|---|---|---|---|---|---|
| 5.01 | PR, main, gates y ejecución | COMPLETO | PARCIAL | Workflow y actionlint | Ejecución remota de la rama |
| 5.02 | Lint y formato | COMPLETO | COMPLETO | Checkstyle y Maven | — |
| 5.03 | Maven, integración, contrato y cobertura explicada | COMPLETO | COMPLETO | Maven final y JaCoCo histórico | — |
| 5.04 | Escaneo de secretos | COMPLETO | COMPLETO | Gitleaks local | Distinguir historial y árbol actual |
| 5.05 | SAST, SCA, política y excepciones | PARCIAL | PARCIAL | Trivy y gate SARIF | CodeQL real de la rama |
| 5.06 | Protección de main | FALTANTE | FALTANTE | Política y pasos | Activar reglas en GitHub |
| 5.07 | Revisión humana de PR | PARCIAL | PARCIAL | PR #14 histórico | Aprobación del candidato |
| 5.08 | Imagen no privilegiada e identidad | COMPLETO | COMPLETO | Docker build e identidad local | — |
| 5.09 | SBOM y escaneo de imagen | COMPLETO | PARCIAL | CycloneDX y Trivy | Resolver o acreditar correspondencia VEX en el digest |
| 5.10 | Reproducibilidad e inmutabilidad | PARCIAL | PARCIAL | Dockerfile fijado; workflow por digest | Verificar GHCR; paquetes del SO sin pin completo |
| 5.11 | Staging, migración, health, SAT y DAST | PARCIAL | PARCIAL | Laboratorio y Compose | Staging del candidato en GitHub |
| 5.12 | Aprobación de release | FALTANTE | FALTANTE | production-approval declarada | Configurar revisores |
| 5.13 | Rollback de despliegue | PARCIAL | COMPLETO | Rollback local | Ensayo con DB conservada |
| 5.14 | SemVer y changelog | COMPLETO | COMPLETO | Tags históricos y changelog local | — |

## Observabilidad y operación

| ID | Requisito | Estado anterior | Estado actual | Evidencia | Pendiente |
|---|---|---|---|---|---|
| 6.01 | Logs estructurados | COMPLETO | COMPLETO | Log de recepción | — |
| 6.02 | Correlación y redacción | PARCIAL | COMPLETO | Búsqueda de credenciales de laboratorio | — |
| 6.03 | Tasas, percentiles y 429 | PARCIAL | COMPLETO | PromQL, k6 y muestreo | — |
| 6.04 | Profundidad, edad, reintentos y DLQ | PARCIAL | PARCIAL | Prometheus e IT | Contrastar muestras de cada métrica en candidato final |
| 6.05 | Trazas HTTP en Jaeger | COMPLETO | COMPLETO | Traza de recepción | — |
| 6.06 | Spans PostgreSQL | NO VERIFICADO | COMPLETO | Traza de insert y proyección | — |
| 6.07 | Propagación AMQP/consumidor | PARCIAL | COMPLETO | TraceId común en Jaeger | — |
| 6.08 | Health y dependencias | COMPLETO | COMPLETO | Health y smoke del laboratorio | — |
| 6.09 | Reglas de Prometheus | COMPLETO | COMPLETO | promtool | — |
| 6.10 | Panel operacional | COMPLETO | COMPLETO | Consultas PromQL verificadas | La prueba comprueba consultas, no capturas de UI |
| 6.11 | Alertas de pipeline | FALTANTE | PARCIAL | Anotación de fallo y transporte sintético | Entrega de un fallo real desde GitHub |
| 6.12 | Entrega operativa | FALTANTE | PARCIAL | Alertmanager local | Canal externo y responsable |
| 6.13 | Runbook y reconciliación | PARCIAL | COMPLETO | Runbook, IT y rollback | — |
| 6.14 | Comparación de herramientas | COMPLETO | COMPLETO | Comparación Sprint 4 | — |

## Calidad

| ID | Requisito | Estado anterior | Estado actual | Evidencia | Pendiente |
|---|---|---|---|---|---|
| 7.01 | Arquitectura y capas | COMPLETO | COMPLETO | README y ADR 0001 | — |
| 7.02 | Errores y validaciones | COMPLETO | COMPLETO | IT HTTP y SAT | — |
| 7.03 | Configuración externa | COMPLETO | COMPLETO | Compose y configuración de staging | — |
| 7.04 | Configuración segura en despliegue | PARCIAL | PARCIAL | Credenciales efímeras y Compose | Validar entorno remoto |
| 7.05 | Ausencia de credenciales reales | NO VERIFICADO | NO VERIFICADO | Gitleaks y muestra de logs | Resultados de alcance acotado |
| 7.06 | Reproducción y soporte | PARCIAL | COMPLETO | V9000, SAT y runbook | — |
| 7.07 | Migraciones versionadas | COMPLETO | COMPLETO | Flyway V1–V4 y laboratorio | — |
| 7.08 | Dependencias justificadas | COMPLETO | COMPLETO | POM y ADR de seguridad | — |
| 7.09 | Ausencia de duplicación problemática | NO VERIFICADO | NO VERIFICADO | Revisión parcial | Sin análisis exhaustivo de clones |
| 7.10 | Acoplamiento y valores fijos | PARCIAL | PARCIAL | Modelo de pedido y semilla relativa | JDBC directo y alcance limitado del ciclo de pedidos |

## Gestión de proyecto y versiones

| ID | Requisito | Estado anterior | Estado actual | Evidencia | Pendiente |
|---|---|---|---|---|---|
| 8.01 | Cuatro sprints y objetivos | COMPLETO | COMPLETO | README de cada sprint | — |
| 8.02 | Artefactos Sprint 1 | COMPLETO | COMPLETO | Reconstrucción documentada del Sprint 1 | — |
| 8.03 | Incremento y review Sprint 2 | PARCIAL | PARCIAL | Reconstrucción y SAT | Acta histórica |
| 8.04 | Cierre Sprint 3 | PARCIAL | PARCIAL | CI previa, rollback local y política | Gobernanza remota |
| 8.05 | Retrospectiva Sprint 4 | COMPLETO | COMPLETO | Retrospectiva histórica | — |
| 8.06 | Cierre Sprint 4 | PARCIAL | PARCIAL | Observabilidad, k6 y rollback | Publicación y presentación |
| 8.07 | Reviews y retrospectivas históricas faltantes | NO VERIFICADO | NO VERIFICADO | Registros de sprints | Actas auténticas |
| 8.08 | Ramas, PR e historial | COMPLETO | COMPLETO | Git local y PR #14 | — |
| 8.09 | ADR y alternativas | COMPLETO | COMPLETO | ADR 0001–0004 | — |
| 8.10 | Release final y demo | PARCIAL | PARCIAL | Guion y release v1.0.2 | Release del candidato y presentación en vivo |

## Estimación académica

Resultado por filas: 70 completas, 24 parciales, 2 faltantes, 3 no verificadas y 1 no aplicable. La nota pondera la importancia del criterio y usa la rúbrica oficial. Es una estimación, sujeta a evaluación docente.

| Criterio | Máximo | Inicial | Actual | Con verificación remota favorable |
|---|---:|---:|---:|---:|
| Requisitos y trazabilidad | 1,0 | 0,80 | 0,90 | 0,90 |
| APIs y contratos | 1,5 | 1,20 | 1,35 | 1,35 |
| Mensajería y patrones | 1,5 | 1,15 | 1,40 | 1,40 |
| Pruebas y aceptación | 1,5 | 1,05 | 1,35 | 1,40 |
| CI/CD y DevSecOps | 1,5 | 1,05 | 1,10 | 1,40 |
| Observabilidad y operación | 1,0 | 0,65 | 0,90 | 0,95 |
| Calidad de implementación | 1,0 | 0,80 | 0,90 | 0,90 |
| Gestión de proyecto y versiones | 1,0 | 0,70 | 0,75 | 0,85 |
| **Total** | **10,0** | **7,40** | **8,65** | **9,15** |

Los puntos recuperados se apoyan en recepción HTTP, pedido diferenciado, pruebas reales de DLQ y fallos, rollback con datos conservados y trazas AMQP/PostgreSQL. La estimación condicionada supone escaneo favorable del digest, revisión humana, protección de main, CodeQL, aprobación de release y alertas verificadas en GitHub. Las actas históricas, la cobertura de contrato y el alcance de la demostración conservan sus límites.
