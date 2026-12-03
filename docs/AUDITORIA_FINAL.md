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
| 2.05 | Esquemas y Swagger | PARCIAL | COMPLETO | ReservationFlowIT compara Swagger efectivo, YAML servido y los seis pares método/ruta. HttpErrorMappingTest verifica ApiKey y los scopes efectivos. Las pruebas de inventario verifican filtros y páginas. | La URL relativa usa el mismo origen de cada entorno. |
| 2.06 | Autenticación y scopes | COMPLETO | COMPLETO | SAT-2 y matriz HTTP | — |
| 2.07 | Idempotencia y conflicto | COMPLETO | COMPLETO | SAT-4 e IT | — |
| 2.08 | Filtros, límites, orden y vacío | PARCIAL | COMPLETO | ReservationFlowIT | — |
| 2.09 | Códigos y Problem Details | PARCIAL | PARCIAL | ReservationFlowIT comprueba campos y contrato en 400/401/403/409/422/429. MessagingFlowIT verifica el 503 de PostgreSQL indisponible. | Cobertura por endpoint y condición de error aún parcial. |
| 2.10 | Dos algoritmos y ráfagas | COMPLETO | COMPLETO | RateLimiterComparisonTest | — |
| 2.11 | 429 y cabeceras | COMPLETO | COMPLETO | Pruebas y Prometheus | — |
| 2.12 | Medición de falsos bloqueos | FALTANTE | COMPLETO | ADR 0003 | — |
| 2.13 | Evolución de contratos | PARCIAL | COMPLETO | OpenApiCompatibilityTest contrasta HTTP y los tres eventos publicados con 6161a9f4. Dos mutaciones controladas son rechazadas. | La recepción se valida como contrato nuevo. |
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
| 3.09 | Adapter, Repository y puertos | PARCIAL | PARCIAL | ADR 0001 justifica JDBC directo con las pruebas de atomicidad, concurrencia y recuperación. | Separación hexagonal parcial. |
| 3.10 | OCP, LSP y DIP | PARCIAL | PARCIAL | ADR 0001/0002/0003 y pruebas de sustitución de políticas, FEFO y rate limiting. | DIP limitado a políticas. |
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
| 4.07 | Contrato de mensajes y HTTP | PARCIAL | COMPLETO | PayloadSchemas valida solicitudes reales, respuestas de las seis operaciones y cuatro payloads reales de eventos con sus JSON Schema. | La proyección del dashboard se valida por HTTP tras consumo. |
| 4.08 | Guion, pasos y resultados SAT | COMPLETO | COMPLETO | Guion y registro final | — |
| 4.09 | Recepción, reserva, reposición y dashboard | PARCIAL | COMPLETO | SAT-0/3/6/7/8 | — |
| 4.10 | Fallos de DB y consumidor | NO VERIFICADO | COMPLETO | MessagingFlowIT | — |
| 4.11 | Pruebas HTTP y DAST | PARCIAL | PARCIAL | IT autenticado por operación para 401/403 y ZAP pasivo autenticado de inventario. | El DAST autenticado cubre un GET. El resto conserva IT autenticado y DAST pasivo general. |
| 4.12 | p95 de reserva | FALTANTE | COMPLETO | k6 del cierre local 68207997, p95 44,51 ms sobre 30 reservas HTTP 201 | La muestra acredita únicamente carga ligera |
| 4.13 | Agotamiento de reintentos y DLQ | FALTANTE | COMPLETO | MessagingFlowIT | — |

## CI/CD y DevSecOps

| ID | Requisito | Estado anterior | Estado actual | Evidencia | Pendiente |
|---|---|---|---|---|---|
| 5.01 | PR, main, gates y ejecución | PARCIAL | PARCIAL | PR #15, run 47143356608 y seis jobs aprobados para f4e3c0f. | La revisión local posterior requiere ejecución remota. |
| 5.02 | Lint y formato | COMPLETO | COMPLETO | Checkstyle y Maven | — |
| 5.03 | Maven, integración, contrato y cobertura explicada | COMPLETO | COMPLETO | Maven final y JaCoCo histórico | — |
| 5.04 | Escaneo de secretos | COMPLETO | COMPLETO | Gitleaks local | Distinguir historial y árbol actual |
| 5.05 | SAST, SCA, política y excepciones | PARCIAL | PARCIAL | CodeQL, política SARIF y Trivy SCA aprobados en el PR #15. | Comprobar el nuevo corte y la aplicabilidad VEX en el digest publicado. |
| 5.06 | Protección de main | FALTANTE | FALTANTE | Política y pasos | Activar reglas en GitHub |
| 5.07 | Revisión humana de PR | PARCIAL | PARCIAL | PR #14 histórico | Aprobación del candidato |
| 5.08 | Imagen no privilegiada e identidad | COMPLETO | COMPLETO | Docker build e identidad local | — |
| 5.09 | SBOM y escaneo de imagen | PARCIAL | PARCIAL | CycloneDX local y del PR #15. Trivy devolvió 1 sobre el nuevo archivo de imagen con VEX. | CVE-2026-47884/47890 y verificación VEX del digest en GHCR. |
| 5.10 | Reproducibilidad e inmutabilidad | PARCIAL | PARCIAL | Bases Docker fijadas por digest, dependencias Maven gestionadas, build y restauración del mismo artefacto por identidad. | No se compararon builds independientes. Paquetes apt y digest de GHCR pendientes. |
| 5.11 | Staging, migración, health, SAT y DAST | PARCIAL | PARCIAL | PR #15 verde para f4e3c0f. Nuevo laboratorio aislado aprobado. | Staging remoto del nuevo digest. |
| 5.12 | Aprobación de release | FALTANTE | FALTANTE | production-approval declarada | Configurar revisores |
| 5.13 | Rollback de despliegue | PARCIAL | COMPLETO | Rollback local | Ensayo con DB conservada |
| 5.14 | SemVer y changelog | COMPLETO | COMPLETO | Tags históricos y changelog local | — |

## Observabilidad y operación

| ID | Requisito | Estado anterior | Estado actual | Evidencia | Pendiente |
|---|---|---|---|---|---|
| 6.01 | Logs estructurados | COMPLETO | COMPLETO | Log de recepción | — |
| 6.02 | Correlación y redacción | PARCIAL | COMPLETO | Búsqueda de credenciales de laboratorio | — |
| 6.03 | Tasas, percentiles y 429 | PARCIAL | COMPLETO | PromQL, k6 y muestreo | — |
| 6.04 | Profundidad, edad, reintentos y DLQ | PARCIAL | COMPLETO | Prometheus registró un reintento, DLQ y edad de 367,93 s. El receptor recibió ConsumerQueueAging real y el dashboard aplicó la recepción una vez. | — |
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
| 7.04 | Configuración segura en despliegue | PARCIAL | PARCIAL | Compose exige credenciales y el laboratorio verifica que las efímeras no aparezcan en el log muestreado. | Validar el entorno final remoto. |
| 7.05 | Ausencia de credenciales reales | NO VERIFICADO | NO VERIFICADO | Gitleaks sobre diff técnico sin hallazgos y revisión de credenciales efímeras del laboratorio. | Resultados limitados al material escaneado. |
| 7.06 | Reproducción y soporte | PARCIAL | COMPLETO | V9000, SAT y runbook | — |
| 7.07 | Migraciones versionadas | COMPLETO | COMPLETO | Flyway V1–V4 y laboratorio | — |
| 7.08 | Dependencias justificadas | COMPLETO | COMPLETO | POM y ADR de seguridad | — |
| 7.09 | Ausencia de duplicación problemática | NO VERIFICADO | NO VERIFICADO | Revisión de filtros, validadores, JDBC y suite modificada. Se reutilizó el validador de contratos. | El muestreo no cubre todos los clones ni toda la complejidad. |
| 7.10 | Acoplamiento y valores fijos | PARCIAL | PARCIAL | MessagingFlowIT comprueba la proyección real de un evento de reserva y su hito de inventario. ADR 0001 explica el acoplamiento JDBC. | El proyecto cubre hitos de inventario y no modela el ciclo de envío. |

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

Resultado por filas: 74 completas, 20 parciales, 2 faltantes, 3 no verificadas y 1 no aplicable. El cierre anterior acreditó 2.05, 2.13 y 4.07. Esta ronda acredita 6.04. La nota pondera la importancia del criterio y usa la rúbrica oficial. Es una estimación, sujeta a evaluación docente.

| Criterio | Máximo | Inicial | Actual | Con verificación remota favorable |
|---|---:|---:|---:|---:|
| Requisitos y trazabilidad | 1,0 | 0,80 | 0,90 | 0,90 |
| APIs y contratos | 1,5 | 1,20 | 1,45 | 1,45 |
| Mensajería y patrones | 1,5 | 1,15 | 1,40 | 1,40 |
| Pruebas y aceptación | 1,5 | 1,05 | 1,45 | 1,45 |
| CI/CD y DevSecOps | 1,5 | 1,05 | 1,10 | 1,40 |
| Observabilidad y operación | 1,0 | 0,65 | 1,00 | 1,00 |
| Calidad de implementación | 1,0 | 0,80 | 0,90 | 0,90 |
| Gestión de proyecto y versiones | 1,0 | 0,70 | 0,75 | 0,85 |
| **Total** | **10,0** | **7,40** | **8,95** | **9,35** |

Los puntos recuperados se apoyan en recepción HTTP, pedido diferenciado, pruebas reales de DLQ y fallos, rollback con datos conservados y trazas AMQP/PostgreSQL. La estimación condicionada supone escaneo favorable del digest, revisión humana, protección de main, CodeQL, aprobación de release y alertas verificadas en GitHub. Las actas históricas, la cobertura de contrato y el alcance de la demostración conservan sus límites.
### Alcance de la reevaluación local

El PR #15 y su ejecución remota corresponden a `f4e3c0f`. Los ajustes posteriores se verifican localmente. Los resultados están en [cierre técnico](sprint-4/resultados/cierre-tecnico/RESUMEN.md). La mejora pondera Swagger y contratos reales, el gate de compatibilidad y la diferenciación de un reintento recuperado. La nota condicionada sigue sujeta a revisión humana, políticas activas, alertas remotas, validación de GHCR y demostración.

- **Técnico:** ampliar los escenarios de errores por ruta, DAST autenticado, reproducibilidad binaria y correspondencia VEX en el artefacto de registro.
- **Propietario o revisor:** reglas y revisión de `main`, entorno y aprobación de publicación, destino de fallos, autorización de una promoción y validación del digest remoto.
- **Equipo o docente:** revisión y retrospectivas históricas, alcance de la demostración en vivo y aceptación del recorrido vertical de pedidos.
### Criterios abiertos y tipo de intervención

La columna **Prueba disponible** indica qué parte del criterio ya tiene respaldo. «Técnica» corresponde a una corrección o comprobación que aún afecta el cumplimiento. «Persona» identifica una aprobación, configuración del propietario o evidencia histórica que el código no puede aportar.

| ID | Consigna | Prueba disponible | Técnica pendiente | Persona | Mejora opcional |
|---|---|---|---|---|---|
| `1.10` | Obligatorio | IT, SAT, k6 | Resolver el gate del candidato final | Autorizar promoción | Carga a escala de producción |
| `1.12` | Obligatorio | Backlog, tests, PR e índice | — | Revisión vinculada al corte | — |
| `2.09` | Obligatorio | Problemas HTTP reales y pruebas de mapeo | Casos aplicables aún sin cobertura | — | Matriz cartesiana de errores ajenos a una ruta |
| `3.09` | Obligatorio como patrón justificado | ADR y pruebas de persistencia | — | Valorar alcance de la separación | Segundo motor o puertos sin consumidor |
| `3.10` | Obligatorio | ADR, sustitución de políticas, FEFO e IT | — | Validación de diseño | Abstraer cada consulta JDBC |
| `4.11` | Obligatorio | IT autenticado y DAST de laboratorio | Completar alcance de DAST si una ruta obligatoria queda sin evidencia | — | Escaneo activo indiscriminado |
| `5.01` | Obligatorio | CI del PR y pruebas locales | CI del nuevo SHA | Revisión del resultado | — |
| `5.05` | Obligatorio | CodeQL y Trivy en CI | Acreditar gate sobre corte definitivo | — | — |
| `5.06` | Obligatorio | Política escrita | — | Activar y comprobar Ruleset o protección de main | — |
| `5.07` | Obligatorio | PR abierto | — | Revisión independiente | — |
| `5.09` | Obligatorio | CycloneDX y comparaciones Trivy | VEX y gate del digest a promover | Autorizar la publicación | — |
| `5.10` | Obligatorio como construcción reproducible e identidad verificable | Bases fijadas, build y rollback por identidad | Identidad del artefacto de registro | Autorizar el candidato | Identidad binaria entre builds independientes |
| `5.11` | Obligatorio | Smoke, SAT y DAST locales y del PR anterior | Verificar staging en el nuevo corte | Autorizar destino de staging, si aplica | Staging permanente |
| `5.12` | Obligatorio | Entorno declarado en workflow | — | Configurar revisor y demostrar espera y aprobación | — |
| `6.04` | Obligatorio | Métricas Prometheus y recuperación real | Verificar edad y entrega si falta registro real | — | Probar toda variante de cola |
| `6.11` | Obligatorio | Anotación y transporte de laboratorio | Verificar entrega de fallo de GitHub | Elegir receptor y autorizar prueba | Integrar varios receptores |
| `6.12` | Obligatorio como evidencia de operación | Runbook y entrega local | — | Confirmar responsable y destino operativo | Guardias de producción |
| `7.04` | Obligatorio | Compose exige claves, muestra de logs saneada | Verificar entorno definitivo | Configurar gestor del entorno autorizado | — |
| `7.05` | Obligatorio como manejo seguro | Gitleaks y revisión de logs | Escanear el corte final en CI | — | Certificar ausencia absoluta |
| `7.09` | Obligatorio como mantenibilidad | Revisión selectiva y reutilización del validador | — | Revisión de código | Certificar ausencia absoluta de clones |
| `7.10` | Obligatorio dentro del recorrido vertical | Proyección diferenciada de reserva y pedido | — | Validar alcance en defensa | Fulfillment completo |
| `8.03` | Obligatorio | Incremento y SAT | — | Acta auténtica del Sprint 2 | — |
| `8.04` | Obligatorio | Evidencias de Sprint 3, CI y rollback | — | Revisión y gobernanza | — |
| `8.06` | Obligatorio | Evidencias Sprint 4, k6 y observabilidad | Gates del candidato | Presentación y autorización release | — |
| `8.07` | Obligatorio | Registros existentes de los cuatro sprints | — | Aportar reviews y retrospectivas auténticas faltantes | — |
| `8.10` | Obligatorio | Guion 10–12 minutos y releases históricos | Verificar candidato publicado | Aprobar release y realizar demo | Grabar video |
