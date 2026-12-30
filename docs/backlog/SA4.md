# SA4. Alta de gimnasio segura y con estado

**Estado:** abierto
**Depende de:** SA2, MG1

## Endpoints

`POST /api/super-admin/register-gym` (existente). Corresponde a A5.

## Alcance

- Permitir que un admin tenga varios gimnasios. Nombre repetido responde 409 (hoy 401).
- Guardar solo `gym.owner`; dejar de escribir `tenant` y `gym` en el usuario ADMIN.
- Migración `public/V4`: columna `status` (`PROVISIONING`, `ACTIVE`, `SUSPENDED`, `FAILED`), índice en `gyms.owner_id` y completar `users.gym_id` de TRAINER y MEMBER.
- Si Flyway falla, el gimnasio queda en `FAILED` y se puede reintentar sin duplicar el schema. Revisar los límites de la transacción.

## Listo cuando

- Tests de alta correcta, segundo gimnasio del mismo dueño (no altera el primero), nombre repetido y fallo de aprovisionamiento.
