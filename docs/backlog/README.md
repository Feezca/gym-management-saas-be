# Backlog de auditoría

Estado verificado por lectura de código el 29/12/2026 (sin ejecutar tests). Fuente: `auditoria-backend-gym.md` (histórico, no hace falta leerlo).

Orden sugerido: de arriba hacia abajo. Uso: `/fix-finding C5`.

| ID | Estado | Problema |
|---|---|---|
| [C2](C2.md) | parcial | Secretos publicados en el repositorio |
| [M1](M1.md) | parcial | El handler genérico convierte JSON inválido, 405 y denegaciones de método en 500 |
| [M3](M3.md) | abierto | Si falla `SET search_path`, la conexión no se cierra |
| [A1](A1.md) | abierto | Rutinas no funciona |
| [A3](A3.md) | abierto | Dar de baja un entrenador no le quita el acceso |
| [A4](A4.md) | abierto | `createdAt` nunca se completa |
| [A6](A6.md) | abierto | Alta de pagos sin validación |
| [A12](A12.md) | abierto | Los gimnasios nuevos pueden crearse sin el CHECK de `trainers.payment_type` |
| [A9](A9.md) | abierto | `Progress` admite un solo registro por socio |
| [A10](A10.md) | abierto | Borrar un socio con historial falla |
| [M7](M7.md) | abierto | Faltan índices en FKs (`payments.member_id`, `members.trainer_id`, `routines.member_id`) |
| [M10](M10.md) | abierto | La respuesta omite `trainerId` |
| [M11](M11.md) | abierto | Listados sin paginar |
| [A11](A11.md) | abierto | Versión de framework sin parches |
| [M4](M4.md) | parcial | Sin `jti`: dos logins en el mismo segundo generan el mismo token y violan `UNIQUE` |
| [M5](M5.md) | abierto | La app arranca con tenants desactualizados |
| [M6](M6.md) | abierto | `baselineOnMigrate` sobre un esquema no vacío puede saltear V1 |
| [M8](M8.md) | abierto | El catálogo se copia una vez: ejercicios globales nuevos no llegan a tenants |
| [M12](M12.md) | abierto | DEBUG de seguridad y emails en consola |
| [M13](M13.md) | abierto | Dos altas simultáneas pueden repetir el nombre de un gimnasio |
| [B1](B1.md) | parcial | Comentario de expiración incorrecto |
| [B2](B2.md) | abierto | `show-sql` anidado donde no tiene efecto |
| [B3](B3.md) | parcial | README desactualizado |
| [B4](B4.md) | parcial | Código muerto |

## Resueltos

- **C1** Cualquiera puede crear un SUPERADMIN: endpoint eliminado; primer SUPERADMIN por `SuperAdminBootstrapRunner`. Revisar `users` en entornos ya expuestos.
- **C3** MEMBER y TRAINER pueden administrar todos los socios: `@PreAuthorize` por método excluye a MEMBER. Los `1L` de rutinas siguen en A1.
- **C4** El refresh token sirve como access token: claim `typ` validado.
- **A2** Refresh y logout exigen access token: refresh y logout son `permitAll`.
- **C5** Dos gimnasios pueden compartir esquema: esquema `gym_<uuid>`; se rechazan nombres repetidos. Revisar datos ya creados (debe dar 0 filas): `SELECT left(schema_name, 63), count(*) FROM public.gyms GROUP BY 1 HAVING count(*) > 1;`
- **C6** Errores internos expuestos al cliente: el handler genérico responde un mensaje genérico con ID de correlación y registra la excepción con `log.error`.
- **M2** El `catch` vuelve a llamar `doFilter`: una request podría ejecutarse dos veces: el filtro llama una sola vez a `doFilter`.
- **B5** Archivo vacío versionado pese a estar en `.gitignore`: `.env` ya no está versionado; hay `.env.example`.
- **A8** Deshabilitar un usuario no tiene efecto inmediato: el filtro rechaza a los deshabilitados; login y refresh ya lo controlaban. Si se agrega un endpoint para deshabilitar, revocar ahí los refresh tokens.
- **A7** Sin tenant se usa `public`: `TenantInterceptor` responde 403 a un usuario sin gimnasio fuera de `/api/auth`; el SUPERADMIN ya no accedía a rutas de tenant.
- **A5** El alta de gimnasio no es atómica y pisa asignaciones: un dueño puede tener varios gimnasios y un gym nuevo no pisa su asignación (hasta la selección de gimnasio y los roles por gym, un admin solo accede al primero y un TRAINER nombrado dueño no puede administrar el suyo); se completa `gym_id`; Flyway corre al final y un fallo revierte gym y usuario. No se agregó estado `PROVISIONING`: si Flyway falla puede quedar un esquema huérfano. Los admins creados antes siguen con `gym_id` nulo.
