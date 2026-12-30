# MG2. Listar mis gimnasios

**Estado:** abierto
**Depende de:** MG1

## Endpoints

`GET /api/me/gyms`

## Alcance

- Devuelve `id`, nombre y estado de los gimnasios del usuario (nunca el nombre del schema).
- ADMIN: por `owner_id`. TRAINER y MEMBER: el propio.
- No requiere `X-Gym-Id`.

## Listo cuando

- Tests con dueño de cero, uno y dos gimnasios.
