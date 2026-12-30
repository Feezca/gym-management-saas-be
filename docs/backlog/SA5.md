# SA5. Consultar y editar gimnasios

**Estado:** abierto
**Depende de:** SA4

## Endpoints

`GET /api/super-admin/gyms`, `GET /api/super-admin/gyms/{id}`, `PUT /api/super-admin/gyms/{id}`

## Alcance

- Listado paginado, búsqueda por nombre y filtro por estado.
- Solo se edita el nombre; el schema nunca cambia.

## Listo cuando

- Tests de listado, detalle, edición, 404 y 409.
