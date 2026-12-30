# SA3. Consultar admins

**Estado:** abierto
**Depende de:** SA2

## Endpoints

`GET /api/super-admin/admins`, `GET /api/super-admin/admins/{id}`

## Alcance

- Listado paginado con tamaño máximo, búsqueda por nombre o email y filtro `withoutGym` (según `gyms.owner_id`).
- La respuesta incluye la lista de gimnasios del admin y nunca la contraseña.

## Listo cuando

- Tests de listado, filtro, 404 y 403 para otros roles.
