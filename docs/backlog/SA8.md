# SA8. Suspender y reactivar gimnasios

**Estado:** abierto
**Depende de:** SA5, MG1

## Endpoints

`PATCH /api/super-admin/gyms/{id}/status`

## Alcance

- Un gimnasio `SUSPENDED` responde 403 a cualquier usuario. El dueño puede seguir usando sus otros gimnasios.
- TRAINER y MEMBER de ese gimnasio no pueden operar.
- No se borra ningún dato.

## Listo cuando

- Tests de bloqueo y reactivación; los demás gimnasios del mismo dueño no se ven afectados.
