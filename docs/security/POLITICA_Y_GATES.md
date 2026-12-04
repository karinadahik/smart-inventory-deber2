# Controles de seguridad y promoción

| Control | Condición bloqueante | Evidencia esperada |
|---|---|---|
| Gitleaks | Hallazgo informado por el escáner | Job `secrets-scan` aprobado |
| CodeQL | Resultado SARIF con nivel `error` o regla con puntuación de seguridad de al menos 7 | SARIF y paso de política aprobados |
| Trivy SCA | Hallazgo alto o crítico, aunque todavía carezca de arreglo | Job `sca` aprobado |
| Trivy de imagen | Hallazgo crítico, aunque todavía carezca de arreglo | Escaneo sobre el ID local de PR o el digest OCI del candidato |
| SBOM | Error al generar el inventario | CycloneDX asociado al artefacto inspeccionado |
| ZAP pasivo | Error, fallo o advertencia no aceptada | Reportes JSON y HTML |

El VEX existente se limita a las condiciones justificadas en [la evaluación de alcance](vex-assessment.md). Una excepción nueva requiere vulnerabilidad, componente, motivo, evidencia, responsable, fecha de revisión y caducidad. Corregir el hallazgo o tramitar la excepción antes de promoverlo. La recolección de logs puede fallar sin cambiar la decisión del smoke test, SAT o escaneo.

## Resultado del candidato local del 3 de diciembre de 2026

- Gitleaks escaneó 21 commits, con código 0 y sin hallazgos. Esa ejecución cubrió el historial Git.
- Trivy SCA devolvió 0 para el POM con el filtro alto/crítico. El escaneo de la imagen local devolvió **1** y reportó `CVE-2026-47884` y `CVE-2026-47890` en `spring-webmvc:6.2.19` como críticos. El VEX existente nombra el producto GHCR y el resultado para el archivo de imagen local mantuvo ambos hallazgos. En ese corte todavía no se había verificado la referencia exacta de CI. La comparación posterior se documenta en el [ADR 0004](../adr/0004-spring-mvc-vex-y-candidato.md).
- Spring clasifica sus avisos como medio y bajo, respectivamente, y lista 6.2.20 como corrección de soporte empresarial y 7.0.9 como corrección abierta. La política conservó el bloqueo del scanner y no amplió el VEX ni incorporó una migración mayor de Spring para obtener un resultado verde. [Aviso CVE-2026-47884](https://spring.io/security/cve-2026-47884/) · [Aviso CVE-2026-47890](https://spring.io/security/cve-2026-47890/)
- ZAP pasivo devolvió 0, con 120 comprobaciones aprobadas y cero advertencias. El SBOM CycloneDX fue generado por Maven. La publicación del SBOM de la imagen y la ejecución real de CodeQL se documentan en las [ejecuciones de GitHub Actions](../evidencias-finales/INDICE.md#verificación-remota-del-candidato).
- La política SARIF aceptó una entrada sintética con severidad 1 y rechazó otra con severidad 7. Esta prueba valida la decisión del gate, de forma aislada. El análisis real de CodeQL se registró en GitHub Actions.

## Política de integración y publicación

1. Crear una regla activa para `main` en Settings → Rules → Rulesets. Exigir pull request y una revisión aprobatoria, descartar aprobaciones tras cambios y exigir resolución de conversaciones. Restringir bypass, force push y borrado.
2. Exigir rama actualizada y estos checks del workflow `ci`: `secrets-scan`, `build-test`, `sast`, `sca`, `package` y `PR staging, SAT and DAST`. Seleccionar los nombres que GitHub ofrezca tras una primera ejecución autorizada. Los jobs de staging de `main` y tags no son checks de PR.
3. En Settings → Environments → `production-approval`, habilitar revisores obligatorios y evitar autoaprobación donde el plan de GitHub lo permita. Limitar el entorno a tags de release previstos. Verificar en una ejecución autorizada que el job espere a un revisor independiente.
4. Confirmar en un PR controlado que un check pendiente o fallido y la ausencia de una revisión deshabiliten el merge. Confirmar que el release referencie el digest OCI validado por `deploy-staging` y `dast-sat` en el mismo workflow y para el mismo commit.

## Matriz HTTP

| Riesgo | Comprobación / evidencia |
|---|---|
| Autorización vertical | SAT-2 comprueba ausencia de clave y scope insuficiente. SAT-0 usa `inventory:receive` y el SAT de reservas usa otro scope. |
| Aislamiento horizontal | `ReservationFlowIT.httpScopesClientIsolationAndSanitizedErrorsMatchTheDocumentedModel` verifica que una clave de idempotencia igual corresponda a reservas distintas en dos clientes. El inventario es compartido según el modelo actual. |
| Entrada e inyección | La prueba HTTP rechaza identificadores y ordenación fuera de las listas admitidas. La consulta vincula los valores con parámetros JDBC y selecciona el identificador de orden desde un mapa fijo. |
| Errores y cabeceras | La integración verifica `problem+json`, validación 400/422, `nosniff` y `same-origin`. La prueba de PostgreSQL pausado verifica 503 y `Retry-After`. |
| Trazas y datos sensibles | El procedimiento local comprueba que el identificador de correlación aparezca en JSON y que la clave de laboratorio no aparezca en los logs. |
