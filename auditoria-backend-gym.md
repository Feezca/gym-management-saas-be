# Auditoría técnica — gym-management-saas-be

**Repositorio:** `Feezca/gym-management-saas-be`, rama `main`, commit `b823797`
**Fecha:** 27/12/2026
**Método:** lectura estática. No se compiló, no se corrieron tests ni migraciones, no se instalaron dependencias y no se modificó el repositorio. Lo que depende de ejecución figura como **[A validar]**.

Rutas abreviadas: `…/` = `src/main/java/com/gym/`; `db/` = `src/main/resources/db/migration/`.

---

## 1. Resumen ejecutivo

El backend es un **prototipo temprano**. No está listo para producción ni para vender.

- **Lo más sólido:** el tenant sale del usuario autenticado y no de un header; hay un esquema por gimnasio con Flyway; las contraseñas usan BCrypt; el CRUD de productos y ejercicios está razonablemente armado.
- **Lo más urgente:** cualquier persona puede crearse un SUPERADMIN, la clave JWT está publicada en un repositorio público y el rol MEMBER puede administrar a todos los socios.
- **Lo que no funciona:** rutinas está roto (la entidad no coincide con la tabla). Refresh y logout exigen un access token. Los socios no tienen fecha de creación, así que las estadísticas mensuales dan 0.
- **Lo que falta:** planes, membresías, vencimientos, deuda, equipamiento, usuarios socios y todo lo relativo a freemium/premium.

| Severidad | Cantidad |
|---|---|
| Crítico | 6 |
| Alto | 11 |
| Medio | 12 |
| Bajo | 5 |

## 2. Stack detectado

| Componente | Versión / estado |
|---|---|
| Java | **17** (toolchain, `build.gradle.kts:12`). El pedido menciona Java 21: no coincide |
| Spring Boot | 3.2.5, sin soporte open source desde el 31/12/2024 |
| Build | Gradle 8.5, Kotlin DSL |
| Persistencia | Spring Data JPA / Hibernate (versión gestionada por Boot) |
| Base de datos | PostgreSQL, driver 42.7.3 |
| Migraciones | Flyway (versión gestionada por Boot) |
| Seguridad | Spring Security + jjwt 0.12.5 |
| Otros | Lombok, Jakarta Validation |
| Tests | JUnit 5 + Mockito |
| Docker, CI, Actuator, OpenAPI | Ausentes |

## 3. Arquitectura actual

Monolito en capas (Controller → Service → Repository), con paquetes separados para entidades y repositorios `public_` y `tenant`.

```mermaid
flowchart TD
    C[Cliente] --> F[JwtAuthenticationFilter]
    F -->|busca usuario| PU[(public.users)]
    F --> TC[TenantContext ThreadLocal]
    F --> S[SecurityConfig: reglas por ruta]
    S --> I[TenantInterceptor]
    I --> CT[Controllers] --> SV[Services] --> R[Repositories]
    R --> H[Hibernate] --> RS[CurrentTenantIdentifierResolver]
    RS --> TC
    H --> CP[SchemaMultiTenantConnectionProvider]
    CP -->|SET search_path| DB[(PostgreSQL)]
    DB --> P[public: users, gyms, refresh_tokens, exercises]
    DB --> T[gym_x: members, trainers, payments, products, rutinas...]
    GS[GymService / TenantMigrationRunner] --> FW[Flyway por esquema] --> DB
```

**Observaciones de diseño**

- `MemberService` también gestiona entrenadores (alta, búsqueda, baja): conviene un `TrainerService` cuando se toque ese código.
- `AuthController` tiene `@Transactional`; la transacción corresponde al servicio.
- Los mappers conviven con métodos `mapToResponse` privados en cada servicio.
- `SpecificationService` se inyecta en dos servicios y no se usa.
- Hay dos mecanismos que fijan el tenant (filtro e interceptor).
- Los paquetes `service.impl` y `service.<módulo>.impl` mezclan dos convenciones.

## 4. Módulos y funcionalidades

| Módulo | Estado | Detalle |
|---|---|---|
| Alta de gimnasio | Parcial | Crea esquema y asigna admin. Sin edición, baja ni listado |
| Login | Implementado con fallas | Ver refresh/logout |
| Registro de admins | Parcial | Sin control de email duplicado |
| Socios | Parcial | CRUD y búsqueda; permisos incorrectos; borrado físico |
| Entrenadores | Parcial | Alta, listado, baja. La baja no quita el acceso |
| Productos | Implementado (CRUD) | Sin ventas ni movimientos de stock |
| Catálogo de ejercicios | Implementado | Global + selección por gimnasio |
| Pagos | Parcial, frágil | Alta y listado, casi sin validación |
| Rutinas | **Roto** | Mapeo incorrecto, IDs fijos, sin ejercicios |
| Pago a entrenadores | Solo modelo | Entidad, tabla y repositorio |
| Progreso y entrenamientos | Solo modelo | Sin servicios ni endpoints |
| Usuarios socios (rol MEMBER) | Ausente | El rol existe, no hay forma de crearlos |
| Planes y membresías | Ausente | `membershipType` es texto libre |
| Vencimientos, renovaciones, deuda | Ausente | |
| Máquinas y equipamiento | Ausente | Solo el enum `Equipment` del catálogo |
| Freemium / premium | Ausente | |

## 5. Entidades y relaciones

### Esquema `public`

| Entidad | Relaciones | Notas |
|---|---|---|
| `User` | N:1 `Gym` (nullable) | Guarda `gym_id` y `tenant_name`: dato duplicado que puede divergir |
| `Gym` | N:1 `User` (owner) | `schema_name` único; sin estado ni plan |
| `RefreshToken` | N:1 `User` | Token en texto plano |
| `ExerciseGlobal` | — | Catálogo con 23 ejercicios iniciales |

### Esquema de cada gimnasio

| Entidad | Relaciones | Problema |
|---|---|---|
| `Member` | N:1 `Trainer` (obligatorio) | Obliga a tener entrenador; email no único; sin vínculo con `User` |
| `Trainer` | — | Vinculado a `User` solo por email |
| `Payment` | N:1 `Member` | Sin período ni plan; `method` libre |
| `Product` | — | Stock sin restricción de no negativo |
| `Exercise` | N:1 `ExerciseGlobal` (único) | |
| `Routine` | N:1 `Member`, N:1 `User` | **La tabla tiene `trainer_id`, la entidad usa `user_id`** |
| `WorkoutLog` | N:1 `Routine`, `Member` | Sin uso |
| `WorkoutExerciseLog` | N:1 `WorkoutLog`, `Exercise` | Sin uso |
| `Progress` | 1:1 `Member` | Solo permite **un** registro por socio |
| `ProgressPhotos` | N:1 `Progress` | La misma tabla se mapea además como `@ElementCollection` |
| `TrainerPayment` | N:1 `Trainer` | Sin uso |

No existe relación rutina ↔ ejercicios: `db/tenant/V2` borró `exercises` (que tenía `routine_id`, series, repeticiones y descanso) y no la reemplazó.

## 6. Endpoints

Permiso = lo que hoy aplica `SecurityConfig` más `@PreAuthorize`.

| Método | Ruta | Propósito | Permiso efectivo | Observación |
|---|---|---|---|---|
| GET | `/api/auth/test` | Prueba | Autenticado | Eliminar |
| POST | `/api/auth/register-first-admin` | Crear SUPERADMIN | **Público** | C1 |
| POST | `/api/auth/login` | Login | Público | |
| POST | `/api/auth/refresh` | Renovar tokens | Autenticado | A2 |
| POST | `/api/auth/logout` | Revocar refresh | Autenticado | A2 |
| GET | `/api/auth/me` | Usuario actual | Autenticado | |
| POST | `/api/super-admin/register-admin` | Crear ADMIN | SUPERADMIN | 200, no 201 |
| POST | `/api/super-admin/register-gym` | Crear gimnasio | SUPERADMIN | C5, A5 |
| POST | `/api/super-admin/members` | Crear socio | SUPERADMIN | Falla: `public` no tiene `members` [A validar] |
| POST | `/api/admin/staff` | Crear entrenador | ADMIN, SUPERADMIN | 200, no 201 |
| GET | `/api/admin/staff` | Listar entrenadores | ADMIN, SUPERADMIN | Sin paginar |
| GET | `/api/admin/staff/search` | Buscar | ADMIN, SUPERADMIN | |
| DELETE | `/api/admin/staff/{id}` | Baja | ADMIN, SUPERADMIN | A3 |
| POST | `/api/admin/members` | Alta | ADMIN, SUPERADMIN | Duplica `POST /api/member` |
| GET/PUT/DELETE | `/api/admin/members/{id}` | Ver, editar, borrar | ADMIN, SUPERADMIN | PUT ignora `{id}` |
| POST/GET | `/api/admin/products` | Alta, listado paginado | ADMIN, SUPERADMIN | |
| GET/PUT/DELETE | `/api/admin/products/{id}` | CRUD | ADMIN, SUPERADMIN | |
| POST/GET | `/api/admin/exercises` | Alta, listado paginado | ADMIN, SUPERADMIN | |
| GET/PUT/DELETE | `/api/admin/exercises/{id}` | CRUD | ADMIN, SUPERADMIN | |
| POST | `/api/trainer/routines` | Crear rutina | ADMIN, TRAINER | Roto (A1) |
| GET | `/api/trainer/routines/member/{memberId}` | Rutinas de un socio | ADMIN, TRAINER | Roto |
| GET/DELETE | `/api/trainer/routines/{id}` | Ver, borrar | ADMIN, TRAINER | Roto |
| GET | `/api/member/routines` | Mis rutinas | ADMIN, TRAINER, MEMBER | ID fijo `1L`; roto |
| GET | `/api/member/routines/{id}` | Ver rutina | ídem | Roto; sin control de dueño |
| GET | `/api/member` | Todos los socios | ídem | C3; sin paginar |
| GET | `/api/member/{id}` | Ver socio | ídem | C3 |
| POST | `/api/member` | Alta | ídem | C3 |
| PUT | `/api/member` | Edición | ídem | C3 |
| DELETE | `/api/member/{id}` | Borrado | ídem | C3 |
| GET | `/api/member/search` | Búsqueda | ídem | C3 |
| GET | `/api/member/statistics` | Estadísticas | ídem | A4 |
| GET | `/api/member/recent` | Últimos 4 por `joinDate` | ídem | |
| POST | `/api/payment` | Registrar pago | ADMIN | A6 |
| GET | `/api/payment` | Todos los pagos | ADMIN | Sin paginar |
| GET | `/api/payment/search` | Búsqueda | ADMIN | Ignora `keyword` |

`SecurityConfig` permite `/api/auth/register`, que no existe. El README documenta `GET /api/admin/members`, que tampoco existe.

## 7. Auditoría multi-tenancy

| Aspecto | Resultado |
|---|---|
| Resolución | `users.tenant_name`, leído de la base en cada request. No se confía en el header ni en el claim. **Bien** |
| Limpieza del `ThreadLocal` | `finally` en el filtro y `afterCompletion`. **Bien** |
| Reset de conexión | `search_path` vuelve a `public` al liberar. **Bien** |
| Fallo al fijar esquema | No cierra la conexión (M3) |
| Sin tenant | Cae silenciosamente en `public` (A7) |
| Nombre de esquema | Riesgo de colisión por truncado (C5) |
| Aislamiento en la base | Un solo usuario `postgres` para todo: no hay segunda barrera |
| Transacciones | Flyway usa conexiones propias, fuera de la transacción de `createGym` (A5) |
| Open Session In View | Activo por defecto; la sesión fija el tenant al abrirse. Conviene desactivarlo y probar [A validar] |
| Async / jobs | No hay. Si se agregan, el `ThreadLocal` no se propaga |
| Migraciones de tenants | Al crear el gimnasio y en cada arranque. Un fallo se loguea y la app sigue (M5) |
| Tests de aislamiento | Ninguno |

**Conclusión:** el flujo normal no muestra una fuga directa por manipulación de requests. El aislamiento sí se rompe por tokens falsificables (C2) y por colisión de esquemas (C5).

## 8. Auditoría de seguridad

| Tema | Estado |
|---|---|
| Contraseñas | BCrypt. Sin política de complejidad ni largo mínimo |
| Tokens | Refresh aceptado como access (C4) |
| Expiración access | 3.600.000 ms = 1 hora, aunque el comentario dice 15 minutos |
| Rotación de refresh | Existe. Sin detección de reuso |
| Usuarios deshabilitados | Solo se controla en login (A8) |
| Autorización | Por rol, sin control de propiedad del recurso |
| CSRF | Deshabilitado; aceptable con Bearer en header |
| CORS | Solo `localhost:3000`, fijo en código |
| Fuerza bruta | Sin rate limiting ni bloqueo |
| Separación de roles | SUPERADMIN / ADMIN / TRAINER / MEMBER. No hay rol de empleado o recepción |

## 9. Tests y calidad

No se ejecutaron.

| Test | Qué cubre |
|---|---|
| `JwtUtilTest` | Generación, claims, validez. Sin casos negativos |
| `GymServiceTest` | Alta feliz y admin inexistente |
| `TenantProvisioningServiceImplTest` | Que llame a `migrate()` |
| `TenantMigrationRunnerTest` | Iteración y tolerancia a fallos |
| `MemberServiceImplTest` | Principalmente alta de entrenadores |

**Sin pruebas:** autenticación, filtro, `SecurityConfig`, controllers, pagos, productos, ejercicios, rutinas, repositorios, migraciones y aislamiento entre tenants. No hay ningún test de integración, y por eso el error de mapeo de `Routine` pasa desapercibido. No hay medición de cobertura.

**Deuda:** dos `Placeholder` con ID `1L`, un bloque de seguridad comentado, tres `System.out.println`, un log `"rompeeee"`, métodos de repositorio sin uso y README desactualizado (dice que Hibernate crea las tablas y que el tenant va en `X-Tenant-ID`).

## 10. Problemas por severidad

### CRÍTICO

**C1. Cualquiera puede crear un SUPERADMIN**
- **Ubicación:** `…/config/SecurityConfig.java:72`; `…/service/auth/impl/AuthServiceImpl.java:115-142`
- **Evidencia:** ruta `permitAll` y el control `adminCount > 0` comentado (líneas 116-119).
- **Impacto:** control de la plataforma: crear admins y gimnasios, y reasignar un admin existente a otro gimnasio.
- **Solución:** eliminar el endpoint y crear el primer superadmin con un comando o variable de entorno de arranque. Revisar la tabla `users` de cualquier entorno expuesto.

**C2. Secretos publicados en el repositorio**
- **Ubicación:** `src/main/resources/application.yml:8` y `:38`
- **Evidencia:** contraseña de base y clave JWT literales, también en el historial.
- **Impacto:** con la clave se puede firmar un token para cualquier email existente y entrar a los datos de su gimnasio.
- **Solución:** rotar ambos, leerlos de variables de entorno sin valor por defecto y considerar comprometidos los anteriores.

**C3. MEMBER y TRAINER pueden administrar todos los socios**
- **Ubicación:** `…/controller/MemberController.java:22`, `44-83`
- **Evidencia:** el controller permite los tres roles en alta, edición, borrado, listado y estadísticas, sin control de propiedad.
- **Impacto:** un socio podría leer datos personales de todo el gimnasio o borrarlos. Hoy no hay alta de usuarios MEMBER, pero los TRAINER sí existen.
- **Solución:** dejar la gestión en `/api/admin`; para socios, solo endpoints `/me` que resuelvan el ID desde el usuario autenticado.

**C4. El refresh token sirve como access token**
- **Ubicación:** `…/security/JwtUtil.java:41`; `…/security/JwtAuthenticationFilter.java`
- **Evidencia:** misma clave, sin claim de tipo; el filtro solo mira subject y expiración.
- **Impacto:** un refresh token da acceso durante 7 días, incluso después del logout.
- **Solución:** agregar claim `typ` y validarlo, o usar un refresh token opaco guardado como hash.

**C5. Dos gimnasios pueden compartir esquema**
- **Ubicación:** `…/service/gym/impl/GymServiceImpl.java:39-50`; `db/public/V1__init_public.sql:26`
- **Evidencia:** `"gym_" + nombre` sin límite de largo. PostgreSQL trunca identificadores a 63 bytes; la unicidad se compara con el texto completo.
- **Impacto:** dos nombres largos con el mismo comienzo apuntan a los mismos datos. Es poco probable por accidente, pero la consecuencia es exposición total. [A validar con una prueba]
- **Solución:** generar el esquema con un ID o UUID corto, validar contra `^[a-z][a-z0-9_]{0,62}$` y no derivarlo del nombre comercial.

**C6. Errores internos expuestos al cliente**
- **Ubicación:** `…/exception/GlobalExceptionHandler.java:74-82`
- **Evidencia:** devuelve `ex.getMessage()` y no registra la excepción.
- **Impacto:** puede revelar SQL, nombres de esquemas y restricciones, también en rutas públicas; además no queda rastro para diagnosticar.
- **Solución:** mensaje genérico con ID de correlación y `log.error` completo.

### ALTO

**A1. Rutinas no funciona**
- **Ubicación:** `…/domain/tenant/entity/Routine.java:22-23`; `db/tenant/V1__init_tenant.sql:43`; `…/service/tenant/impl/RoutineServiceImpl.java:28-29`; `…/controller/TrainerController.java:30`; `…/controller/MemberController.java:35`
- **Evidencia:** la entidad usa `user_id` hacia `User`; la tabla tiene `trainer_id` hacia `trainers`. Socio y entrenador están comentados al crear.
- **Impacto:** las consultas y altas fallan.
- **Solución:** `trainer` → `Trainer` con `trainer_id`, asignar ambos, resolver IDs desde el usuario y crear `routine_exercises` (series, repeticiones, descanso, orden).

**A2. Refresh y logout exigen access token**
- **Ubicación:** `…/config/SecurityConfig.java:72`
- **Evidencia:** no están en `permitAll`.
- **Impacto:** con el access vencido no se puede renovar; el usuario debe loguearse otra vez.
- **Solución:** permitir ambas rutas; se autentican con el refresh token del body. Hacerlo junto con C4.

**A3. Dar de baja un entrenador no le quita el acceso**
- **Ubicación:** `…/service/tenant/impl/MemberServiceImpl.java:256-263`
- **Evidencia:** solo borra la fila de `trainers`; `public.users` queda habilitado. Si tiene socios, la FK hace fallar el borrado.
- **Impacto:** un ex empleado conserva acceso, o la baja termina en error 500.
- **Solución:** baja lógica, deshabilitar el usuario, revocar tokens y reasignar socios.

**A4. `createdAt` nunca se completa**
- **Ubicación:** `…/entity/BaseEntity.java:13-20`
- **Evidencia:** tiene `@CreatedDate` pero no `@EntityListeners(AuditingEntityListener.class)`; solo `Routine` lo agrega.
- **Impacto:** `createdAt` queda nulo en socios, pagos, productos y entrenadores; "nuevos este mes" da 0.
- **Solución:** poner el listener en `BaseEntity` y completar los datos existentes con una migración.

**A5. El alta de gimnasio no es atómica y pisa asignaciones**
- **Ubicación:** `…/service/gym/impl/GymServiceImpl.java:33-72`
- **Evidencia:** Flyway corre fuera de la transacción; no se verifica si el admin ya tiene gimnasio; no se llama `owner.setGym`.
- **Impacto:** esquemas huérfanos, admin que pierde su gimnasio anterior y `gym_id` nulo.
- **Solución:** estado `PROVISIONING/ACTIVE/FAILED`, reintento idempotente y rechazo si ya está asignado.

**A6. Alta de pagos sin validación**
- **Ubicación:** `…/dto/request/CreatePayment.java:19-27`; `…/service/tenant/impl/PaymentServiceImpl.java:60-77`
- **Evidencia:** sin anotaciones; `amount` es `String` convertido con `Long.valueOf`; se recibe un `MemberResponse` entero.
- **Impacto:** un importe con decimales o un campo nulo produce 500; se aceptan importes negativos. No hay idempotencia.
- **Solución:** `memberId`, `BigDecimal @Positive`, `@NotNull` en fecha y estado.

**A7. Sin tenant se usa `public`**
- **Ubicación:** `…/config/CurrentTenantIdentifierResolver.java:23`
- **Evidencia:** un ADMIN sin gimnasio o un SUPERADMIN en `/api/admin` consultan `public`.
- **Impacto:** errores 500; `exercises` existe en ambos lados con estructura distinta.
- **Solución:** fallar explícitamente en operaciones de tenant.

**A8. Deshabilitar un usuario no tiene efecto inmediato**
- **Ubicación:** `…/security/UserPrincipal.java:55`; `AuthServiceImpl.java:74-112`
- **Evidencia:** `isEnabled()` devuelve siempre `true`; refresh no lo controla.
- **Impacto:** un usuario deshabilitado puede seguir operando y renovando.
- **Solución:** devolver `user.getEnabled()` y validarlo en filtro y refresh.

**A9. `Progress` admite un solo registro por socio**
- **Ubicación:** `db/tenant/V1__init_tenant.sql:124`; `…/domain/tenant/entity/Progress.java:19`
- **Impacto:** no hay historial de evolución.
- **Solución:** quitar el `UNIQUE`, usar `@ManyToOne` y una sola forma de mapear las fotos.

**A10. Borrar un socio con historial falla**
- **Ubicación:** `MemberServiceImpl.java:141-148`
- **Evidencia:** borrado físico con FKs desde pagos, rutinas y progreso.
- **Impacto:** error 500, y sin concepto de baja que preserve el historial.
- **Solución:** `DELETE` = pasar a `INACTIVE` con fecha y motivo.

**A11. Versión de framework sin parches**
- **Ubicación:** `build.gradle.kts:3`
- **Impacto:** vulnerabilidades sin corrección open source.
- **Solución:** actualizar a una línea 4.x soportada, en una etapa propia y con tests de integración previos.

### MEDIO

| # | Ubicación | Evidencia e impacto | Solución |
|---|---|---|---|
| M1 | `GlobalExceptionHandler.java:74` | El handler genérico convierte JSON inválido, 405 y denegaciones de método en 500 | Extender `ResponseEntityExceptionHandler`, manejar `AccessDeniedException` |
| M2 | `JwtAuthenticationFilter.java:93-95` | El `catch` vuelve a llamar `doFilter`: una request podría ejecutarse dos veces | El `try` debe envolver solo el parseo del token |
| M3 | `SchemaMultiTenantConnectionProvider.java:38-47` | Si falla `SET search_path`, la conexión no se cierra; el esquema se concatena | Cerrar al fallar, validar el identificador |
| M4 | `JwtUtil.java:41`; `V1__init_public.sql:61` | Sin `jti`: dos logins en el mismo segundo generan el mismo token y violan `UNIQUE`; emails muy largos exceden 255 [A validar] | Token opaco o `jti`, y guardar hash |
| M5 | `TenantMigrationRunner.java:33-40` | La app arranca con tenants desactualizados | Registrar estado y bloquear el tenant fallido |
| M6 | `FlywayFactoryImpl.java:32`; `application.yml:15` | `baselineOnMigrate` sobre un esquema no vacío puede saltear V1 | Desactivarlo salvo en la migración inicial de una base existente |
| M7 | `db/tenant/V1`, `V3` | Faltan índices en FKs (`payments.member_id`, `members.trainer_id`, `routines.member_id`); `progress_photos` sin PK; email de socio no único | Migración V5 |
| M8 | `db/tenant/V2` | El catálogo se copia una vez: ejercicios globales nuevos no llegan a tenants; V2 borra datos de la tabla anterior | Definir alta explícita o sincronización |
| M9 | `SuperAdminServiceImpl.java:30-43` | Email duplicado termina en 500 | Verificar y devolver 409 |
| M10 | `MemberMapper.java`; `AdminController.java:71-75` | La respuesta omite `trainerId`; `PUT /{id}` usa el ID del body | Mapear el campo y usar el ID de la ruta |
| M11 | Controllers de listados; `BaseFilterDto.java` | Listados sin paginar; `size=0` produce 500; `id` y `active` se ignoran | `Pageable` con máximo |
| M12 | `application.yml`, filtro, resolver | DEBUG de seguridad y emails en consola; sin perfiles | Perfiles `dev`/`prod` y logger |

### BAJO

| # | Ubicación | Problema | Solución |
|---|---|---|---|
| B1 | `application.yml:39` | Comentario de expiración incorrecto | Fijar 900000 una vez resuelto A2 |
| B2 | `application.yml:30` | `show-sql` anidado donde no tiene efecto | Mover o quitar |
| B3 | `README.md` | Desactualizado | Reescribir arranque y endpoints |
| B4 | `AuthController.java:38-41`, `SpecificationService` | Código muerto | Eliminar |
| B5 | `.env` | Archivo vacío versionado pese a estar en `.gitignore` | Reemplazar por `.env.example` |

## 11. Faltantes para un MVP comercializable

**Imprescindible**
1. Planes (precio, duración) y membresías con inicio, vencimiento, renovación y estado.
2. Cobros ligados a un período, con deuda y vencidos calculados.
3. Gestión de gimnasios: listar, suspender, reactivar.
4. Cambio y recuperación de contraseña.
5. Baja lógica y auditoría de quién registró cada pago.
6. Rol de recepción.
7. Dockerfile, Compose, CI, backups y restauración probada.
8. Documentación OpenAPI para el frontend.

**Puede esperar**
- Portal del socio, progreso y registro de entrenamientos.
- Equipamiento y mantenimiento.
- Ventas de productos, liquidación de entrenadores.
- Cobro online, notificaciones y límites freemium/premium.

Para vender el servicio al principio, podés facturar a mano y manejar solo un estado activo/suspendido por gimnasio.

## 12. Recomendaciones

- **Mantener** el monolito y el esquema por tenant. No hace falta rediseñar.
- **Testcontainers con PostgreSQL** antes de refactorizar: migraciones, mapeos y aislamiento entre dos gimnasios.
- `ddl-auto: validate` en los tests para detectar divergencias. En multi-tenant hay que verificar que valide contra un esquema de tenant.
- Usuario de base sin privilegios de superusuario; evaluar uno separado para migraciones.
- DTOs de alta y edición separados.

## 13. Roadmap

Las duraciones son una estimación orientativa para una persona con dedicación completa.

| Etapa | Contenido | Estimación | Listo cuando |
|---|---|---|---|
| 0. Contención | C1, C2, C3 | 1-2 días | No hay rutas de escalada ni secretos vigentes |
| 1. Seguridad y aislamiento | C4, C5, C6, A2, A7, A8, M1-M3 | 1 semana | Tests de integración de auth y dos tenants |
| 2. Lo existente funciona | A1, A3-A6, A9, A10, M7, M9-M11 | 1-2 semanas | Cada endpoint tiene un caso feliz y uno de error |
| 3. Núcleo del negocio | Planes, membresías, vencimientos, deuda | 2-3 semanas | Alta → cobro → vencimiento → renovación |
| 4. Operación | A11, Docker, CI, perfiles, backups, OpenAPI | 1-2 semanas | Despliegue reproducible y restauración probada |
| 5. Piloto | Un gimnasio real con datos controlados | 2-4 semanas | Feedback que ordene lo siguiente |
| 6. Expansión | Portal del socio, rutinas avanzadas, freemium, pagos online | Según piloto | |
