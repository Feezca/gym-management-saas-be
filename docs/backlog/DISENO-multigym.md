# Diseño: un dueño con varios gimnasios

**Estado:** propuesto

## Modelo
- La propiedad se define solo en `public.gyms.owner_id` (ya es N:1, no hace falta migrar).
- Cada gimnasio conserva su propio schema.
- Para ADMIN, `users.tenant_name` y `users.gym_id` dejan de usarse.
- TRAINER y MEMBER siguen en un único gimnasio (`users.tenant_name`).

## Gimnasio activo
El cliente envía `X-Gym-Id` en cada request de tenant. Es un selector, no una credencial: el servidor verifica la propiedad y obtiene de la base el nombre del schema.

| Caso (ADMIN) | Resultado |
|---|---|
| Header con un gimnasio propio y activo | Se usa ese schema |
| Header con un gimnasio ajeno o inexistente | 403 |
| Sin header y con un solo gimnasio | Se usa ese |
| Sin header y con varios, o con ninguno, en una ruta de tenant | Error explícito (400 / 403), nunca `public` |

TRAINER y MEMBER: se ignora el header.
Las rutas de `/api/auth`, `/api/me` y `/api/super-admin` no requieren gimnasio.

## Alternativas descartadas
- **Gimnasio dentro del JWT:** obliga a reemitir tokens al cambiar y a recordar la elección en el refresh.
- **`/api/gyms/{gymId}/...`:** muy explícito, pero cambia todas las rutas actuales.
- **Tabla `user_gyms`:** sirve para co-administradores o entrenadores en varias sedes. Agregarla cuando exista esa necesidad.

## Fuera de alcance
Reportes consolidados entre gimnasios y compartir socios entre sedes.
