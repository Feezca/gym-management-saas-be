# MG1. Resolver el gimnasio activo en cada request

**Estado:** abierto
**Depende de:** SA1

Diseño: `DISENO-multigym.md`. Cubre A7 para ADMIN.

## Alcance

- Resolver el tenant en un solo lugar (`JwtAuthenticationFilter`) según la tabla del diseño.
- Quitar la asignación de tenant de `TenantInterceptor`: hoy usa `principal.getTenant()` y pisaría la elección.
- Agregar `X-Gym-Id` a los headers permitidos por CORS en `SecurityConfig`.
- El claim `tenant` del JWT no debe usarse para resolver nada.
- Actualizar la regla de tenancy en `AGENTS.md`, `.claude/rules/security.md` y `.claude/agents/tenant-reviewer.md`: el header solo selecciona y siempre se valida contra la propiedad.

## Listo cuando

- Tests con un dueño de dos gimnasios: cada header ve solo sus datos.
- Tests de 403 con el gimnasio de otro dueño, falta de header con dos gimnasios y dueño sin gimnasios.
- TRAINER no puede cambiar de gimnasio enviando el header.
