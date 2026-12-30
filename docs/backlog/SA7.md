# SA7. Habilitar y deshabilitar admins

**Estado:** abierto
**Depende de:** SA3

## Endpoints

`PATCH /api/super-admin/admins/{id}/status`

## Alcance

- Incluye A8: `isEnabled()` real y control en el filtro.
- Al deshabilitar, revocar refresh tokens.

## Listo cuando

- Test: un access token ya emitido deja de funcionar.
