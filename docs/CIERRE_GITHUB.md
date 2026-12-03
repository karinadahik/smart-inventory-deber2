# CI del PR y configuración pendiente

## Estado verificado

- El [ruleset 28676714](https://github.com/karinadahik/smart-inventory-deber2/rules/28676714) está activo para `main`. La API de reglas efectivas devolvió bloqueo de borrado, bloqueo de force push, exigencia de PR y checks. El PR requiere una aprobación independiente, descarta aprobaciones obsoletas, exige resolver conversaciones y exige rama actualizada. La lista de bypass está vacía.
- `production-approval` admite únicamente tags `v*`. GitHub no mostró colaboradores directos independientes. La aprobación obligatoria y la verificación de autoaprobación y bypass quedan pendientes hasta que haya un revisor autorizado.
- El job `pipeline-failure` registra el fallo dentro del repositorio mediante una anotación y un resumen de Actions. La recepción de una notificación personal o institucional requiere evidencia adicional y una persona autorizada.

## Selección de archivos

Versionar el código, pruebas, migraciones V3/V4 y V9000 de laboratorio, contratos, Docker Compose, workflow, scripts, reglas de observabilidad, documentos, evidencias sanitizadas de `docs/sprint-4/resultados/` y paquete local de `docs/evidencias-finales/`. Excluir `target/`, imágenes exportadas, cachés, credenciales, archivos de entorno y registros sin sanitizar. Los 13 PNG y el índice local son evidencia de defensa y deben conservarse.

## Comandos utilizados para preparar la rama

Revisar primero el estado y cada ruta. El PR #15 ya fue abierto desde esta rama.

```bash
git switch feature/final-compliance-smart-inventory
git diff --check
git status --short --untracked-files=all
git add -- .github .dockerignore .gitattributes Dockerfile README.md docker-compose.yml docker-compose.ci.yml docker-compose.alerting.yml docs openapi ops perf pom.xml scripts src
git diff --cached --check
git diff --cached --name-status
git ls-files -- target
git commit -m "feat: cerrar el recorrido de inventario y sus verificaciones"
git push --set-upstream origin feature/final-compliance-smart-inventory
```

El PR debe indicar recepción, pedido, DLQ, rollback, trazas y evidencia por digest. Debe adjuntar la auditoría y declarar el resultado del escáner de imagen. Solicitar a otro colaborador autorizado una revisión de código.

## Checks y promoción

- Seleccionar los checks, reglas de revisión y revisores independientes según [la política de gates](security/POLITICA_Y_GATES.md). Los revisores de production-approval deben ser colaboradores autorizados e independientes del solicitante. El equipo debe confirmar sus nombres.
- CodeQL, SCA, Gitleaks, SBOM, Trivy de imagen, staging, SAT y DAST aprobaron en el PR #15. Consultar los enlaces en el [índice de evidencias](evidencias-finales/INDICE.md#verificación-remota-del-candidato). Contrastar el digest de GHCR con la imagen de staging y el release. Validar que el VEX coincida con ese repositorio, digest y subcomponente. Si Trivy sigue devolviendo 1, detener la promoción.
- Definir un receptor institucional o interno autorizado para los fallos de pipeline y probar recepción. La anotación de Actions y el receptor local no acreditan entrega remota.
- Tras superar los gates, confirmar el corte exacto y preparar un candidato SemVer. Un incremento menor desde v1.0.2 es razonable por la nueva operación compatible. El equipo debe confirmar la versión y autorizar cualquier tag o release.

## Pendientes de la auditoría agrupados

| Estado anterior | IDs y requisito | Qué permitiría cerrarlos |
|---|---|---|
| Faltante (2) | 5.06 protección de main, 5.12 aprobación de release | Intervención del propietario en Rulesets y Environments. |
| Parcial (6) | 1.10 NFR y gate de imagen, 5.01 CI remota, 5.05 SAST/política, 5.09 SBOM/imagen, 5.11 staging, 7.04 configuración segura remota | Ejecuciones remotas verificadas. 1.10 y 5.09 dependen además de resolver el gate crítico. |
| Parcial (4) | 1.12 trazabilidad de revisión, 5.07 revisión humana, 8.04 cierre Sprint 3, 8.06 cierre Sprint 4 | Revisión del candidato y evidencias de gobernanza o presentación. El cierre de Sprint 4 también depende de la publicación autorizada. |
| Parcial (4) | 5.10 identidad y reproducibilidad, 6.11 alerta de pipeline, 6.12 entrega operativa, 8.10 release y demo | Digest y pruebas remotas, responsable y destino aprobados, y autorización de publicación. La reproducibilidad binaria conserva un pendiente técnico. |
| Parcial (5) | 2.09 Problem Details, 3.09 adaptadores/puertos, 3.10 SOLID, 4.11 seguridad HTTP/DAST, 7.10 acoplamiento/estado de pedido | Cobertura técnica adicional o validación del alcance académico. Los criterios 2.05, 2.13, 4.07 y 6.04 se cerraron localmente. Consultar la [auditoría actualizada](AUDITORIA_FINAL.md). |
| Parcial (1) | 8.03 review del Sprint 2 | Acta o evidencia histórica auténtica. |
| No verificado (3) | 7.05 ausencia de credenciales reales, 7.09 ausencia de duplicación problemática, 8.07 actos históricos | Escaneo de alcance declarado, revisión técnica de duplicación y registros auténticos del equipo, respectivamente. Ningún escáner certifica ausencia absoluta. |

## Pasos manuales del propietario

1. En el repositorio, abrir **Settings → Rules → Rulesets → New branch ruleset**. Configurar **Active**, seleccionar `main` como destino y dejar vacía la lista de bypass. Activar **Restrict deletions**, **Block force pushes** y **Require a pull request before merging**.
2. Dentro de la regla de PR, exigir una aprobación humana con permisos de escritura, descartar aprobaciones obsoletas, exigir aprobación del último cambio por una persona distinta de quien lo subió y exigir resolución de conversaciones. En **Require status checks to pass**, exigir rama al día y seleccionar las comprobaciones de CI indicadas en la política. Una vez guardado, comprobar que la sección de merge del PR muestre la revisión y los checks pendientes o bloqueantes.
3. En **Settings → Environments → production-approval**, añadir un revisor independiente con acceso al repositorio, activar **Prevent self-review**, deshabilitar el bypass administrativo si la opción está disponible y limitar los despliegues mediante **Selected branches and tags** a tags `v*` con tipo **Tag**. Verificar una espera de aprobación en la primera ejecución por tag autorizada. La disponibilidad de revisores depende del plan y la visibilidad. [Entornos de GitHub](https://docs.github.com/en/actions/reference/workflows-and-actions/deployments-and-environments)
4. La persona que dispara el workflow puede abrir sus **Settings → Notifications → System → Actions** y seleccionar **On GitHub** o **Email**, con **Only notify for failed workflows**. Comprobar la recepción con un fallo autorizado. Este ajuste es personal. Un receptor de equipo implica designar propietario, obtener autorización y verificar entrega. [Notificaciones de Actions](https://docs.github.com/en/subscriptions-and-notifications/how-tos/managing-github-actions-notifications)
