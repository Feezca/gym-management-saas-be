---
paths:
  - "src/main/resources/db/migration/**"
  - "src/main/java/com/gym/domain/**"
---
# Entidades y migraciones
- Nunca edites una migración existente: crea la siguiente versión `V<n>__descripcion.sql`.
- `public/` corre al arrancar; `tenant/` corre al crear un gimnasio y en cada arranque, por cada schema.
- Una migración de tenant debe funcionar sobre schemas con datos.
- `ddl-auto=none`: todo cambio de entidad necesita su SQL.
- IDs con secuencias nombradas; mantén alineados SQL y `@SequenceGenerator`.
- No califiques tablas de tenant con el nombre de un schema.
