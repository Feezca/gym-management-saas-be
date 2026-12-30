# SA2. Alta de admins robusta

**Estado:** parcial

**Situación actual:** código y tests escritos; falta ejecutarlos. Incluye M9.
**Depende de:** -

## Endpoints

`POST /api/super-admin/register-admin` (existente).

## Alcance

- Email duplicado responde 409 (cubre M9).
- Responder 201.
- Largo mínimo de contraseña (8).

## Listo cuando

- Tests de 201, 409 y 400.
