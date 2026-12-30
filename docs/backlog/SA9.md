# SA9. Restablecer la contraseña de un admin

**Estado:** abierto
**Depende de:** SA3

## Endpoints

`PUT /api/super-admin/admins/{id}/password`

## Alcance

- Guardar con BCrypt, revocar refresh tokens y no loguear la contraseña.

## Listo cuando

- Test: la contraseña anterior deja de servir.
