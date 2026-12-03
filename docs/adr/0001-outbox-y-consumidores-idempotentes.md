# ADR-0001 · Outbox + consumidores idempotentes

**Estado:** aceptada · **Historias:** US-02, US-03, US-04

**Contexto.** Una reserva debe cambiar el saldo **y** avisar al dashboard y a reposición. Escribir en la BD y publicar al broker son dos sistemas: sin coordinación, un fallo entre ambos pierde el evento (o publica uno de un cambio revertido). 2PC/XA es costoso y frágil.

**Decisión.** El evento se inserta en la tabla `outbox` dentro de la misma transacción que el cambio (`OutboxWriter`, propagación `MANDATORY`). `OutboxPublisher` lee pendientes con `FOR UPDATE SKIP LOCKED`, publica con *publisher confirms* y recién entonces marca `published_at`. La entrega es **al-menos-una-vez**; cada consumidor inserta `(consumer, eventId)` en `processed_event` en la misma transacción que su efecto.

**Alternativas.** Publicar tras el commit (pierde eventos si cae el proceso); 2PC (acoplamiento y disponibilidad); CDC con Debezium (mejor a escala, excesivo para el curso).

**Costos.** Latencia de hasta `poll-ms` (500 ms); tabla `outbox` que crece (requiere purga de filas publicadas); consumo duplicado posible (mitigado).

**Prueba del beneficio.** `ReservationFlowIT.reservationWritesOutboxInTheSameTransaction` y `rejectedReservationRollsBackEverything`; SAT-9 (broker caído).

## Límites de arquitectura

Los controladores HTTP y listeners RabbitMQ actúan como adaptadores de entrada. Los casos de uso coordinan la unidad de trabajo con transacciones Spring. La persistencia usa `JdbcTemplate` directamente, de modo que el acceso a datos queda integrado en los casos de uso y listeners y no requiere una capa Repository adicional. Esto conserva explícitos los bloqueos, la atomicidad de Outbox y el acceso al saldo. El costo es el acoplamiento de esas clases a JDBC. Por ese motivo, la arquitectura se describe como capas con adaptadores de entrada, con una separación hexagonal parcial.

Las interfaces pequeñas de asignación, reposición y rate limiting mantienen ISP y permiten sustituir estrategias sin cambiar los casos de uso. Las pruebas de las dos estrategias de rate limiting y de FEFO respaldan la sustitución en el alcance probado. La inversión de dependencias aplica a las políticas de dominio. Las pruebas de integración con PostgreSQL y RabbitMQ verifican los adaptadores y el límite transaccional, que permanecen compartidos. Se mantuvieron esas fronteras sin introducir interfaces de repositorio que duplicaran el acceso actual.

En la revisión del PR #15 se mantuvo JDBC en los casos de uso. Separar un puerto aportaría valor si hubiera otro motor de almacenamiento o si varias operaciones necesitaran compartir una política de persistencia. En el alcance actual, la transacción de reserva, el bloqueo FEFO y la escritura de Outbox evolucionan juntos. La separación más clara de responsabilidades sigue estando entre política de dominio, coordinación de la transacción y proyección del consumidor. El costo pendiente es que los casos de uso con SQL necesitan PostgreSQL para probar su comportamiento real.
