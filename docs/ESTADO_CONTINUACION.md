# Seguimiento operativo de revisión y publicación

- Referencia de código y ensayo: `841548206c58ce7186f3cd377a0cf0167366ee1d`, rama `feature/final-compliance-smart-inventory`, [PR #15](https://github.com/karinadahik/smart-inventory-deber2/pull/15).
- Validación técnica: [CI 47401316727](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47401316727), siete checks aprobados, 47 pruebas Maven, Checkstyle sin infracciones y Trivy con cero críticas con y sin VEX. Se conservan 29 capturas.
- Cierre documental versionado: `ENTREGA_FINAL.md`, `DEMO_FINAL_10_12_MIN.md` y este registro. Son material de defensa y seguimiento del corte técnico. [Checks de la cabecera](https://github.com/karinadahik/smart-inventory-deber2/pull/15/checks).
- Bloqueo: PR abierto y bloqueado. Ruleset 28676714 activo y sin bypass. La consulta de colaboradores y revisiones no identificó un revisor independiente autorizado. `v1.1.0` no existe. Falta la aprobación efectiva de `production-approval`.
- Siguiente acción del propietario: proporcionar el usuario de GitHub de una persona independiente de la autoría. Debe aceptar acceso Write si aún carece de él. Designarla en `production-approval` con revisión requerida, impedir autoaprobaciones y mantener la restricción de tags `v*`. Confirmar los controles efectivos antes de iniciar la promoción.

## Procedimiento cuando exista revisor

1. Solicitar revisión en PR #15. El revisor comprueba la cabecera exacta, checks, artefacto y evidencia, y envía **Approve**. Si cambia el SHA, verificar el nuevo CI y la aprobación vigente.
2. Cuando GitHub habilite el merge mediante el flujo normal, integrar por squash. Registrar el SHA resultante de `main` y esperar el CI de ese SHA, incluidos staging y SAT/DAST.
3. Verificar que `v1.1.0` sigue libre y que el entorno exige aprobación independiente. Solo después de los controles anteriores, crear el tag en el SHA integrado para iniciar el workflow. El tag inicia la validación y el job `release` queda pendiente del entorno.
4. El revisor del despliegue comprueba el SHA del tag y el digest creado por ese workflow, el escaneo, la salud, SAT y DAST. Autoriza desde **Review deployments** únicamente con las pruebas aprobadas. El workflow publica el release. Confirmar versión, SHA, digest y enlace de evidencia en el release final. Ante cualquier fallo, detener la publicación y registrar el bloqueo.

## Aviso externo e historia

- El [fallo controlado](https://github.com/karinadahik/smart-inventory-deber2/actions/runs/47205551821) acredita recepción en Actions. Para correo, la persona autorizada activa Email en Settings → Notifications → System → Actions y observa el repositorio. Puede reejecutar ese mismo workflow aislado y conservar el correo con el ID del nuevo intento, ocultando dirección y datos personales. La recepción externa sigue sin comprobarse.
- Evidencias originales localizadas: [cierre de Sprint 3](sprint-3/CIERRE.md) y [retrospectiva de Sprint 4](sprint-4/RETROSPECTIVA.md). Las actas históricas faltantes requieren un registro auténtico del equipo. Los restantes bloqueos obligatorios son aprobación, promoción y demostración.
