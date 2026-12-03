# ADR 0004 Spring MVC y verificación del VEX

## Decisión

Conservar Spring Boot 3.5.16 y Spring Framework 6.2.19 para el candidato de laboratorio. Mantener el gate crítico de imagen hasta que el escáner acepte un VEX del artefacto exacto o se pruebe una versión corregida. El VEX existente de GHCR se conserva como antecedente y no se amplía a todos los productos Maven.

## Evidencia y severidad

Los avisos del mantenedor clasifican CVE-2026-47884 como MEDIUM y CVE-2026-47890 como LOW. El JSON de Trivy registra `SeveritySource: ghsa` y `VendorSeverity.ghsa: 4` para ambos. El gate usa la clasificación del JSON y no la reescribe. Las diferencias entre fuentes representan evaluaciones distintas del mismo identificador. [Aviso 47884](https://spring.io/security/cve-2026-47884/) · [Aviso 47890](https://spring.io/security/cve-2026-47890/)

La revisión se limita a este producto. Hay clases de Spring MVC en el JAR, pero los controladores propios son REST y sus rutas de negocio están bajo `/api/v1/`. `ReservationFlowIT.productionMvcRoutesExposeNeitherXsltRenderingNorEventStreams` comprueba los beans y mappings efectivos, y solicita una representación de eventos al GET normal para verificar que el servidor no la negocie. Los recursos de Swagger son estáticos y el servidor publica OpenAPI desde el contrato versionado. La prueba no reproduce vulnerabilidades.

Referencias verificadas: `StockReceiptController.java:22–23`, `InventoryController.java:13–14`, `ReservationController.java:20–21`, `DashboardController.java:8–9` y `ReplenishmentController.java:19–20`. La búsqueda estática en `src/main` de resolutores XSLT, emisores SSE, APIs de vistas y configuradores MVC no encontró coincidencias. `ReservationFlowIT.java:78–103` comprobó la configuración efectiva y HTTP 406 ante una representación SSE solicitada al GET de inventario con autenticación de laboratorio.

El PURL de dependencia es `pkg:maven/org.springframework/spring-webmvc@6.2.19`. Un VEX OpenVEX de imagen debe enlazarlo como subcomponente a un PURL OCI con repositorio y digest del artefacto examinado. La referencia GHCR existente solo coincide si el escáner identifica el producto del repositorio indicado. El archivo de imagen anterior tenía `ArtifactName=/work/candidate.tar` y su metadata carecía de `RepoDigests` y `RepoTags`. Un ID de configuración de imagen tampoco sustituye al digest del manifiesto del registro. [VEX local de Trivy](https://trivy.dev/docs/v0.65/supply-chain/vex/file/)

## Alternativas

- **Spring Framework 6.2.20.** Los avisos lo indican como soporte empresarial. Requiere acceso que el proyecto no posee y no se contratará.
- **Spring Boot 4.0.10.** La documentación de esta versión requiere Spring Framework 7.0.11 o posterior y admite Java 21. Esta ruta abierta incorpora una versión posterior a 7.0.9, pero exigiría validar Servlet 6.1 y Tomcat 11, springdoc compatible, módulos de Boot y Jackson, configuración AMQP y tracing de extremo a extremo. Mezclar Framework 7 con el BOM 3.5 no forma parte de esta decisión. [Requisitos de Boot 4.0](https://docs.spring.io/spring-boot/4.0/system-requirements.html) · [Dependencias gestionadas](https://docs.spring.io/spring-boot/4.0/appendix/dependency-versions/coordinates.html)
- **VEX acotado.** Menor cambio para el laboratorio. Requiere prueba positiva de correspondencia con la imagen, revisiones si cambian rutas o dependencias y mantener disponibles los resultados sin VEX.

Si el repositorio decide actualizar a Boot 4.0.10, revisar primero el BOM completo. El POM fija Tomcat 10.1 y springdoc 2.x. La migración requiere alinear Tomcat 11, Servlet 6.1 y una versión de springdoc compatible con Boot 4, además de verificar la transición de Jackson, los módulos de Actuator y las versiones gestionadas de Spring AMQP, JDBC, Flyway, Micrometer y OTLP. Mantener Java 21. La aceptación exige comparar el OpenAPI servido, ejecutar Maven y Checkstyle, repetir Testcontainers con PostgreSQL y RabbitMQ, validar SAT, DAST y rollback, y generar un SBOM y un escaneo crítico nuevos para el digest resultante. La migración requiere autorización.

La comparación en el daemon local usó la referencia del repositorio canónico y comprobó la misma identidad de imagen. El escáner mantuvo ambos CVE activos sin VEX, con el documento versionado y con un documento de ensayo que fijó el digest exacto. El resultado no acredita la aplicabilidad del VEX para un artefacto publicado en GHCR. [Comparación reproducida](../sprint-4/resultados/cierre-tecnico/trivy-vex-comparacion.txt).

## Migración autorizada

Se conservó el corte `38fb856` en la rama local de respaldo antes de actualizar a Spring Boot 4.0.10 y Spring Framework 7.0.11. El BOM gestiona Tomcat. Flyway y OpenTelemetry usan los módulos de Boot 4. Se conserva Jackson 2 en la frontera HTTP para mantener los payloads existentes. El listener usa el retry de Spring Framework y conserva dos reintentos, jitter, rechazo a DLQ y métricas de fallos y reintentos.

`mvn clean verify` aprobó 46 pruebas, incluidas las de contrato, persistencia, recuperación y mensajería. El workflow publica únicamente el candidato con origen en la rama autorizada del PR #15 tras sus gates y staging. Compara la identidad local con la imagen obtenida por digest del registro, y escanea ese digest con y sin VEX antes de acreditar el candidato.
