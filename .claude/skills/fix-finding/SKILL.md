---
name: fix-finding
description: Corrige un hallazgo del backlog de auditoría (docs/backlog).
argument-hint: "[ID, por ejemplo C5]"
disable-model-invocation: true
---
Hallazgo: $ARGUMENTS

1. Lee solo `docs/backlog/$ARGUMENTS.md`. No leas `auditoria-backend-gym.md`.
2. Confirma que el problema sigue en el código. Las líneas citadas pueden haber cambiado.
3. Si no sabes dónde está, usa el subagente `explorer`.
4. Si el cambio toca más de 3 archivos o una migración, muestra el plan y espera el OK.
5. Escribe un test que falle, luego el arreglo mínimo. Sin refactors aparte.
6. Verifica con el subagente `test-runner`.
7. Si tocó security, config, controller, repository, tenancy o migraciones, usa `tenant-reviewer`.
8. Actualiza el estado en `docs/backlog/README.md` y borra la ficha si quedó resuelto.
9. Resume en 5 líneas, propone el mensaje de commit y no hagas commit.
