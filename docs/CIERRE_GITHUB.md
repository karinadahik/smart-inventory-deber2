# Cierre en GitHub pendiente de autorización

## Selección de archivos

Versionar el código, pruebas, migraciones V3/V4 y V9000 de laboratorio, contratos, Docker Compose, workflow, scripts, reglas de observabilidad, documentos, evidencias sanitizadas de `docs/sprint-4/resultados/` y paquete local de `docs/evidencias-finales/`. Excluir `target/`, imágenes exportadas, cachés, credenciales, archivos de entorno y registros sin sanitizar. Los 13 PNG y el índice local son evidencia de defensa y deben conservarse.

## Comandos para una publicación autorizada

Revisar primero el estado y cada ruta. Estos comandos quedan preparados para ejecución posterior.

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
- Confirmar CodeQL, los resultados SARIF, SCA, Gitleaks, SBOM y Trivy en la ejecución remota. Contrastar el digest de GHCR con la imagen de staging y el release. Validar que el VEX coincida con ese repositorio, digest y subcomponente. Si Trivy sigue devolviendo 1, detener la promoción.
- Definir un receptor institucional o interno autorizado para los fallos de pipeline y probar recepción. La anotación de Actions y el receptor local no acreditan entrega remota.
- Tras superar los gates, confirmar el corte exacto y preparar un candidato SemVer. Un incremento menor desde v1.0.2 es razonable por la nueva operación compatible. El equipo debe confirmar la versión y autorizar cualquier tag o release.
