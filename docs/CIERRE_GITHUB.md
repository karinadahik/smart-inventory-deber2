# Política de integración y gestión de versiones

## Protección de ramas y controles de integración

El [ruleset de main](https://github.com/karinadahik/smart-inventory-deber2/rules/28676714) restringe el borrado y los envíos forzados. Exige un Pull Request, resolución de conversaciones, rama actualizada, controles de integración y aprobación del último cambio por un revisor distinto de quien lo incorporó. Las aprobaciones obsoletas se descartan y la lista de excepciones está vacía.

El [workflow de CI](../.github/workflows/ci.yml) ejecuta compilación, pruebas, Checkstyle, CodeQL, SCA, Gitleaks, análisis de imagen, SBOM y validación en staging con SAT y DAST. Las ejecuciones y sus artefactos se identifican en el [índice de evidencias](evidencias-finales/INDICE.md#verificación-remota-del-candidato). Versionar los artefactos académicos y sus resultados sanitizados. Mantener fuera de Git los binarios locales, cachés, credenciales y archivos de entorno.

## Procedimiento de aprobación del release

1. Solicitar la revisión de código en [PR #15](https://github.com/karinadahik/smart-inventory-deber2/pull/15). El revisor comprueba el SHA de cabecera, los resultados de CI y la evidencia del candidato antes de aprobar el Pull Request.
2. Una vez satisfechos los controles de integración, integrar mediante squash. Registrar el SHA de `main` y verificar su CI, incluido staging y SAT/DAST.
3. Comprobar que `v1.1.0` esté disponible y que `production-approval` mantenga la restricción a tags `v*` y exija un revisor autorizado distinto del solicitante. Verificar la prevención de autoaprobación y el bypass administrativo según las opciones disponibles. Crear el tag únicamente tras la revisión y los controles de integración.
4. Desde **Review deployments**, verificar el SHA del tag, el digest generado por ese workflow, el resultado de Trivy, la salud de staging y SAT/DAST. Si los controles pasan, el revisor puede aprobar el release. Registrar la versión, el SHA y el digest publicados. Un control fallido detiene la promoción.

## Notificación de fallos

El workflow registra el fallo mediante una anotación y un resumen de Actions. El [ensayo controlado](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47205551821) acredita ese canal. La entrega por correo puede comprobarse desde **Settings → Notifications → System → Actions** con un receptor autorizado. El registro debe vincular el mensaje al intento del workflow y ocultar datos personales. [Configuración de notificaciones](https://docs.github.com/en/subscriptions-and-notifications/how-tos/managing-github-actions-notifications).

Consultar el [estado del proyecto](ENTREGA_FINAL.md#estado-del-proyecto) para los requisitos vigentes de integración y publicación.
