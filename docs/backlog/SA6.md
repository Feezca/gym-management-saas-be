# SA6. Asignar o reasignar el admin de un gimnasio

**Estado:** abierto
**Depende de:** SA4, MG1

## Endpoints

`PUT /api/super-admin/gyms/{id}/admin` con `{ "adminUserId": 1 }`

## Alcance

- El nuevo dueño debe tener rol ADMIN y estar habilitado; puede tener otros gimnasios.
- Solo cambia `gyms.owner_id`. El dueño anterior pierde ese gimnasio en el request siguiente y conserva los demás.

## Listo cuando

- Test: el dueño anterior recibe 403 para ese gimnasio y sigue operando los otros; el nuevo ve los datos.
