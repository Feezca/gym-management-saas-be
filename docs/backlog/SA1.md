# SA1. Separar la plataforma de la operación del gimnasio

**Estado:** resuelto

**Situación actual:** código y test (`SuperAdminSeparationSecurityTest`) escritos; tests en verde.
**Depende de:** -

## Endpoints

Sin endpoints nuevos.

## Alcance

- Quitar `SUPERADMIN` de `/api/admin/**` (`SecurityConfig` y `@PreAuthorize` de `AdminController`). Cubre parte de A7.
- Eliminar `POST /api/super-admin/members` (escribe en `public`, donde no hay `members`).
- Quitar `ProductService` y `MemberService` de `SuperAdminController`.

## Listo cuando

- SUPERADMIN recibe 403 en `/api/admin/**`; ADMIN recibe 403 en `/api/super-admin/**`.
