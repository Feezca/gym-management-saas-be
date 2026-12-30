---
paths:
  - "src/main/java/com/gym/{config,security,controller,repository}/**"
---
# Seguridad y multi-tenancy
- El tenant sale del usuario autenticado, nunca de un header, parámetro o body.
- Cada endpoint declara su rol en `SecurityConfig` y/o `@PreAuthorize`; un recurso propio además verifica el dueño.
- No uses IDs fijos como sustituto del usuario autenticado.
- No devuelvas `ex.getMessage()` de errores internos ni entidades JPA.
- Usa SLF4J, no `System.out`; no loguees tokens ni emails.
- Cambios de permisos o autenticación llevan test (401/403 incluidos).
