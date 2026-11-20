# Arquitectura y estructura del proyecto

> Stack: **Java 25 + Spring Boot 4.1 + Spring Modulith** en el backend, **React + TypeScript** en el frontend y **PostgreSQL** como única base de datos.
> Nota: los nombres de dependencias y versiones se verifican al agregarlas (Spring Boot 4 renombró varios starters).

---

## 1. Resumen de decisiones

| Tema | Decisión |
|---|---|
| Backend | Java 25 (LTS), Spring Boot 4.1, Maven |
| Estilo | **Monolito modular** con Spring Modulith, comunicación por eventos y puertos/adaptadores en los bordes |
| Base de datos | PostgreSQL 18, Flyway (migraciones), `ddl-auto=validate` |
| Colas | **Sin Redis**: bandeja de entrada (inbox) en Postgres + registro de eventos de Modulith |
| Tiempo real | SSE (Server-Sent Events) hacia el tablero |
| Auth | **Login local con email y contraseña** (BCrypt, coste 12) + sesión en Postgres vía Spring Session JDBC; autorización por roles `DUENIO` / `EMPLEADO`. Sin OAuth ni JWT |
| Frontend | React + TypeScript + Vite + Tailwind + TanStack Query (entra en R1), como PWA |
| Contrato front/back | OpenAPI (springdoc) → tipos TypeScript con `openapi-typescript`; `schema.d.ts` se commitea y se regenera con `npm run api:types` |
| IA | LLM detrás de un puerto, **dos intérpretes separados** (clientes y dueño), el modelo nunca escribe al usuario |
| Repositorio | **Un solo repo (monorepo)** con `backend/`, `frontend/`, `deploy/` y `docs/` |
| Delivery | Fuera de alcance. PedidosYa se registra como canal con **resumen diario** |

## 2. Alcance que cubre esta arquitectura

Dos productos en uno, entregados en pasos:

1. **Operación:** pedidos (WhatsApp, teléfono, mostrador), tablero en tiempo real, pagos, retiro programado.
2. **Gestión del negocio:** insumos, recetas, costos por empanada y por docena, compras y gastos, costos fijos y punto de equilibrio, margen por canal, y un **asistente por WhatsApp para el dueño** que carga compras y gastos.

| Entrega | Contenido | Módulos |
|---|---|---|
| **Paso 0** | Planilla con 1 o 2 recetas reales (sin código) | — |
| **R0** Fundaciones | Repo, CI, auth, base migrada, despliegue vacío | `usuarios`, `shared` |
| **R1** | Catálogo, insumos, recetas y costo por docena, costos fijos y equilibrio, pedidos con carga manual, tablero, pagos manuales | `catalogo`, `abastecimiento`, `productos` (recetas), `finanzas`, `pedidos`, `pagos`, `tablero`, `configuracion` |
| **R2** | Asistente del dueño (compras y gastos) y alerta de margen por inflación | `asistente`, `mensajeria` |
| **R3** | Bot de clientes, retiro programado, cobro anticipado, piloto con revisión humana | `conversaciones`, `clientes`, `notificaciones` |
| **R4** | "Cantidad previsible" y disponibilidad para la venta a partir del stock, dashboard completo, canal PedidosYa (resumen o importación) | `stock`, `finanzas` |

R2 y R3 pueden intercambiarse según lo que muestre la prueba de demanda.

**Stock adelantado (2026-11-05):** el stock de insumos y empanadas, previsto para R4 como "stock estimado con conteo", ya existe como **libro de movimientos** (módulo `stock`, §6.3.3): las compras lo mueven solas y el conteo es un ajuste. Siguen pendientes la "cantidad previsible" y la disponibilidad para la venta.

## 3. Principios

1. **Monolito modular:** una aplicación desplegable, módulos con fronteras verificadas por herramienta.
2. **Eventos entre módulos:** nadie llama a las entrañas de otro; se publican eventos de dominio.
3. **Puertos y adaptadores:** WhatsApp, el LLM, los pagos y los backups van detrás de interfaces.
4. **Dominio puro:** las reglas de cálculo (precios, costos, equilibrio) son funciones sin Spring ni base de datos, fáciles de testear.
5. **El modelo de IA solo propone datos:** nunca decide precios, nunca ejecuta acciones, nunca le escribe al usuario.
6. **Simple primero:** una sola JVM, una sola base de datos, sin microservicios ni brokers.
7. **Todo lo importante deja rastro:** historial de estados y registro de acciones del asistente.

## 4. Repositorio

### 4.1 ¿Un repo o varios? → Uno solo (monorepo)

**Por qué:**
- Un único historial, una sola cola de PRs y un solo lugar donde buscar.
- Un cambio de API y su pantalla van en **el mismo commit** (contrato front/back siempre sincronizado).
- Un solo CI con filtros por carpeta, y la documentación versionada junto al código.

**Cuándo se reconsideraría:** si el sistema se despliega para varios negocios, el **código** sigue en el monorepo y la **configuración de cada instalación** (variables, dominios, compose) vive en un repo privado aparte.

### 4.2 Estructura

```
empanadas-ops/
├─ backend/                        # Maven · Java 25 · Spring Boot 4.1
│  ├─ pom.xml
│  └─ src/
│     ├─ main/java/com/sanmartin/empanadas_backend/   # ver sección 6.3
│     ├─ main/resources/
│     │  ├─ application.properties
│     │  └─ db/migration/          # V1__..., V2__... (inmutables)
│     └─ test/java/...
├─ frontend/                       # React + TypeScript + Vite + Tailwind
│  ├─ src/
│  │  ├─ api/                      # client.ts (único fetch) + schema.d.ts generado
│  │  ├─ features/                 # auth, inicio, pedidos, catalogo...
│  │  ├─ shared/                   # ui/ (componentes) y lib/ (utilidades)
│  │  └─ app/                      # punto de entrada; rutas a partir de R1
│  └─ package.json
├─ deploy/
│  ├─ docker-compose.yml           # desarrollo: postgres
│  ├─ docker-compose.prod.yml      # (previsto) producción: postgres + api + caddy
│  ├─ Caddyfile                    # (previsto)
│  └─ scripts/                     # (previsto) backup.sh, restore.sh, deploy.sh
├─ docs/                           # arquitectura y decisiones
├─ .github/workflows/              # ci.yml (backend + frontend); deploy.yml (previsto)
├─ .env.example
├─ .gitignore
└─ README.md
```

### 4.3 Flujo de trabajo
- **Ramas cortas** y PR a `main` aunque trabajes solo: el CI corre y queda historia.
- **Conventional Commits** (`feat:`, `fix:`, `docs:`, `chore:`).
- **CI con filtros de ruta:** `backend/**` dispara el CI de Java; `frontend/**`, el de Node.
- **Releases** con tags (`v0.1.0`); el despliegue sale de `main` o de un tag.
- **Migraciones de Flyway inmutables:** si hay un error, se corrige con una migración nueva.

### 4.4 Datos y secretos
- El repositorio **no contiene datos reales** de ningún negocio: menú, precios y costos son de ejemplo.
- Nunca se versionan credenciales, backups ni datos de clientes.
- Los secretos viven solo como variables de entorno; `.env` está ignorado por Git y `.env.example` documenta las variables.

## 5. Vista general

```
                    ┌──────────────────────── VPS (Docker Compose) ────────────────────────┐
Cliente WhatsApp ─► │ Caddy (HTTPS)                                                         │
Dueño WhatsApp ───► │   ├─ /webhooks/* ─┐                                                   │
Tablet (React PWA)─►│   ├─ /api/*  ─────┼─► Spring Boot (una sola JVM) ─► PostgreSQL        │
        ▲           │   └─ estáticos    │      ├─ módulos (Modulith)                         │
        └── SSE ────┤                   │      ├─ inbox de mensajes + worker (@Scheduled)    │
                    │                   │      └─ registro de eventos                        │
                    └──────────────────────────────────────────────────────────────────────┘
                              │                    │                    │
                              ▼                    ▼                    ▼
                    WhatsApp Cloud API        API del LLM       Mercado Pago (R3)
```

## 6. Backend

### 6.1 Stack

| Capa | Tecnología | Comentario |
|---|---|---|
| Lenguaje | Java 25 | Records, `sealed`, pattern matching, hilos virtuales. Sin funciones en preview |
| Framework | Spring Boot 4.1 | Starters modulares (`webmvc`, `data-jpa`, `security`, `validation`) |
| Módulos | Spring Modulith | Verificación de fronteras, eventos y registro de publicación |
| Persistencia | Spring Data JPA + Hibernate | `@Version`, `LAZY`, auditoría (`@CreatedDate`/`@LastModifiedDate`) |
| Migraciones | Flyway | Confirmar soporte de PostgreSQL 18 en la versión que trae el BOM |
| Mapeos | Lombok (MapStruct si los mapeos crecen) | Lombok solo en entidades; DTOs y eventos como `record`. MapStruct todavía no está en el `pom.xml` |
| Validación | Bean Validation | Más validación de dominio propia |
| Seguridad | Spring Security (form login local) + Spring Session (JDBC) | Cookie `httpOnly`, CSRF con `XSRF-TOKEN`, contraseñas BCrypt 12 |
| API | springdoc-openapi | Fuente del cliente TypeScript |
| Errores | `ProblemDetail` | Formato único de errores. El dominio lanza `DatoInvalidoException` (400), `NoEncontradoException` (404) y `ConflictoException` (409) de `shared.exception`, sin depender de Spring Web |
| Validación | Bean Validation en dos lugares | En los DTOs web solo `@NotNull` (forma del JSON y tipos TypeScript estrictos). Las reglas de campo (`@Positive`, `@Digits`, `@PastOrPresent`...) van en el **comando de aplicación**, validado con `@Validated` en el servicio, así protegen a todos los canales (REST y chatbot). Las reglas que necesitan datos (existe, activo, unidad compatible) son código del caso de uso o del dominio. `@PastOrPresent` usa el `Clock` del sistema con la zona del negocio |
| Observabilidad | Actuator (hoy), logging estructurado y Sentry (pendientes) | `/actuator/health` público, el resto de actuator bloqueado |
| Tests | JUnit 5, Mockito, MockMvc, Testcontainers, `ApplicationModules.verify()`; ArchUnit explícito y `@ApplicationModuleTest` cuando haya reglas de capas y más módulos | Postgres real en pruebas |
| LLM | Cliente HTTP propio o SDK oficial si existe | Siempre detrás de un puerto |
| WhatsApp | `RestClient` + Jackson | No hay SDK oficial de Java |
| Hilos | `spring.threads.virtual.enabled=true` (pendiente, entra con WhatsApp/LLM) | Útil para llamadas externas |

### 6.2 Módulos

| Módulo | Responsabilidad | Publica | Consume | Entrega |
|---|---|---|---|---|
| `shared` | Núcleo compartido mínimo: `Dinero`, `Clock`, errores base | — | — | R0 |
| `usuarios` | Usuarios, roles, sesión, números autorizados | —. API pública: `UsuarioActualProvider`, `NombresUsuarios` | — | R0 |
| `configuracion` | Horarios, canales y comisiones, textos, parámetros (hoy la tabla `configuracion` guarda, entre otras, `finanzas.dias_abiertos`, que lee y escribe `finanzas`) | `configuracion.actualizada` | — | R1 |
| `catalogo` | A cuánto se vende la empanada: tarifas (precio por unidad; Común por defecto) y su asignación a cada producto, combos del dueño, calculadora de precios y márgenes de contribución. Disponibilidad, categorías y alias quedan fuera por ahora | —. API pública: `MargenesProductos` / `MargenUnidad` (margen por empanada de cada producto activo), que consume `finanzas` | API pública `RecetasProductos` / `CostoProducto` de `productos` (`allowedDependencies`: `shared`, `productos`) | R1 (hecho) |
| `abastecimiento` | Insumos, compras, gastos, unidades | `CompraRegistrada`, `CompraAnulada`, `CompraCorregida` (hechos); `gasto.registrado`, `insumo.costo_cambiado` (previstos). API pública: `CostosInsumos`, `CantidadInsumo` | — | R1 |
| `productos` | El producto es la empanada (el gusto): su receta (rinde, cantidades brutas) y su costo directo, calculado al leer | — (por ahora). API pública: `RecetasProductos` / `ProductoConReceta`, `CostoProducto` / `EstadoCosto` | API pública `CostosInsumos` de `abastecimiento` | R1 (hecho) |
| `stock` | Stock de insumos y empanadas como libro de movimientos inmutable (ingreso, egreso, ajuste); el saldo es una caché reconstruible. Nadie depende de él | — | `CompraRegistrada`, `CompraAnulada`, `CompraCorregida` (sincrónicos, misma transacción); APIs `CostosInsumos`/`CantidadInsumo`, `RecetasProductos`/`ProductoConReceta` y `NombresUsuarios` | Adelantado de R4 (hecho) |
| `finanzas` | Costos fijos con su frecuencia e historial de montos, días abiertos y punto de equilibrio (hechos); margen por canal y dashboard (previstos). Los sueldos son costos fijos de la categoría `SUELDOS`; no hay ficha de empleado. Solo del dueño | `alerta_margen.generada` (previsto) | API pública `MargenesProductos` de `catalogo` (`allowedDependencies`: `shared`, `catalogo`); `receta.costo_cambiado`, pedidos y pagos (previstos) | R1 (en parte: costos fijos y equilibrio hechos) |
| `pedidos` | Pedidos, ítems, estados, historial, jornadas, retiro programado | `pedido.creado`, `pedido.estado_cambiado` | `pago.registrado` | R1 |
| `pagos` | Pagos manuales y de Mercado Pago | `pago.registrado`, `pago.anulado` | — | R1 / R3 |
| `tablero` | SSE hacia la tablet | — | eventos de pedidos y conversaciones | R1 |
| `mensajeria` | Webhook, inbox, envío, historial, adaptador de WhatsApp | `mensaje.recibido` | solicitudes de envío | R2 |
| `asistente` | Bot del dueño: comandos, confirmación, registro de acciones | — | `mensaje.recibido`, `alerta_margen.generada` | R2 |
| `clientes` | Clientes por teléfono | — | — | R3 |
| `conversaciones` | Bot de clientes: máquina de estados e intérprete de pedidos | `pedido.solicitado`, `conversacion.derivada_a_humano` | `mensaje.recibido` | R3 |
| `notificaciones` | Avisos al cliente y recordatorios | — | `pedido.estado_cambiado`, `pago.registrado` | R3 |

**Decisión:** la **jornada** vive dentro de `pedidos` hasta que exista `caja`; si crece, se extrae.

**Reglas de dependencia**
- Un módulo solo usa la **API pública** de otro (eventos y fachada en su paquete raíz).
- Nadie depende de `internal` de otro. Se verifica con `ApplicationModules.verify()` y con ArchUnit.
- Ciclos entre módulos están prohibidos; se rompen con eventos.

### 6.3 Estructura de paquetes

```
com.sanmartin.empanadas_backend
├─ EmpanadasBackendApplication.java
├─ shared/                        # módulo abierto (OPEN): sus subpaquetes también son públicos
│  ├─ exception/                  # excepciones de negocio, ApiExceptionHandler, ProblemDetailWriter
│  ├─ persistence/                # Auditable
│  └─ config/                     # Clock y zona del negocio, validación (ClockProvider), OpenAPI
├─ abastecimiento/                # R1: insumos y compras (costo de reposición)
├─ usuarios/                      # R0: login, sesión, roles
│  ├─ Rol.java                    # API pública del módulo
│  ├─ UsuarioActual.java
│  ├─ UsuarioActualProvider.java
│  ├─ internal/
│  │  ├─ domain/                  # Usuario, Email
│  │  ├─ application/             # casos de uso (servicio), command/ (lo que entra) y query/ (lo que sale)
│  │  ├─ infrastructure/          # JPA, seguridad (SecurityConfig, UserDetailsService)
│  │  └─ web/                     # AuthController, MeController y DTOs
├─ pedidos/                       # R1: misma forma
├─ productos/                     # Producto (la empanada) + Receta + IngredienteReceta; costo al leer; API pública: RecetasProductos, ProductoConReceta
├─ abastecimiento/                # API pública: UnidadBase, CostoInsumo, CostosInsumos, CantidadInsumo y los eventos de compra; el resto en internal/
├─ stock/                         # libro de movimientos de insumos y empanadas; todo en internal/ (nadie depende de él)
└─ …
```

**Qué va en cada capa (hexagonal pragmático, ver ADR 13)**
- `domain`: reglas y cálculos puros, y las **invariantes** de cada objeto (por ejemplo, el total de una compra lo mantiene `addItem`). Las entidades llevan anotaciones JPA; su lógica no llama a JPA.
- `application`: casos de uso, que orquestan el dominio y las **reglas que necesitan contexto** (que algo exista, que no esté repetido en la base, que otro módulo lo permita).
  - `command/`: lo que entra para cambiar algo (`RegistrarCompra`), con Bean Validation, validado con `@Validated` en el servicio para que todos los canales (REST, chatbot) reciban las mismas reglas.
  - `query/`: lo que sale para leer (`CompraResumen`, `CompraDetalle`). Los servicios devuelven estos records, no entidades: la entidad JPA no sale de la transacción.
- `infrastructure`: repositorios de Spring Data y adaptadores de servicios externos (WhatsApp, LLM, pagos), estos últimos siempre detrás de un puerto.
- `web`: controllers y DTOs de la API; la validación web es solo de forma (`@NotNull`).

**Convenciones de nombres:** los verbos técnicos van en inglés (`get`, `update`, `add`, `lockByIds`, `nextCodigo`) y los conceptos del dominio en español (`Compra`, `Insumo`, `anular`, `reemplazoDe`).

**Identificadores:** el `id` es una clave técnica y nunca se muestra. Lo que ve la gente es un **código de negocio** propio (por ejemplo `compra.codigo`, de la secuencia `compra_codigo_seq`), que se conserva cuando una edición reemplaza un registro.

**Formato del código de compra:** el value object `CodigoCompra` (en `abastecimiento/internal/domain`) es el único que conoce el texto: el número 12 se muestra `CO-12` (prefijo `CO-`, sin ceros a la izquierda) y `CodigoCompra.parse` lee `CO-12`, `co-12`, ` CO-12 ` o `12` (lo demás no es un código: `Optional.empty()`, sin excepción). La base guarda el número (`bigint`, para ordenar y para la secuencia); la API expone `codigo` (número) y `codigoVisible` (texto), así el frontend no formatea. La búsqueda del listado usa el mismo `parse`: si el texto entero es un código, filtra por ese código exacto en lugar del `LIKE`.

**Reglas de edición de un insumo:** el nombre se cambia siempre (`Insumo.rename`; único sin importar mayúsculas, excluyéndose a sí mismo); la unidad base solo si el insumo no tiene ningún ítem de compra, anulada o no (lo decide el servicio, porque necesita datos). Desactivar/reactivar es un borrado lógico (`deactivate`/`activate`, 409 si ya estaba así); un insumo inactivo no se lista por defecto (`?estado=ACTIVOS|INACTIVOS|TODOS`) y `Compra.addItem` lo rechaza. La edición concurrente se detecta con la `version` que manda el cliente (409 si no coincide); el servicio bloquea la fila (`lockByIds`) para que una compra simultánea no se cuele entre el chequeo de "tiene compras" y el cambio de unidad.

**Editar sin cambios:** `corregirCompra` arma una compra transitoria con lo que llegó (mismas reglas de `addItem`, sin pedir código a la secuencia, nunca se guarda) y le pregunta a la original `isSameAs`; si es igual, devuelve la original sin anular ni crear nada. La comparación es contenido, no identidad: las entidades JPA no redefinen `equals`/`hashCode`.

Eventos y DTOs como `record`; los eventos como `sealed interface` cuando haya variantes.

### 6.3.1 Listados paginados

- **La base filtra, ordena y pagina.** Los listados que crecen (compras) se consultan con una proyección (`CompraResumen`) que no carga colecciones; a la JVM llegan solo las filas de la página. El detalle (`CompraDetalle`) se pide aparte (`GET /{id}`) y es el único que carga los ítems (`@EntityGraph`).
- **Contrato:** `GET /api/compras?texto=&estado=VIGENTES|ANULADAS|TODAS&desde=&hasta=&pagina=0&tamanio=20` (`texto` puede ser un código, `CO-12`) devuelve `Pagina<T>` (`contenido`, `pagina`, `tamanio`, `total`, `totalPaginas`), un record propio en `shared/persistence`; el `Page` de Spring no se expone.
- **Límites en el servicio:** tamaño 20 por defecto y 100 como máximo, página ≥ 0, `desde` ≤ `hasta`. Fuera de rango es 400.
- **Fail fast:** un parámetro inválido (estado desconocido, fecha mal escrita) es 400, nunca se ignora en silencio.
- **Búsqueda por texto:** `PatronBusqueda.contiene` arma el `LIKE` (`%texto%`, en minúsculas) y escapa `%` y `_` (`ESCAPE '\'`).
- **Búsqueda por código:** si el texto entero es un código (`CodigoCompra.parse`), el servicio manda `codigo` y no el patrón: `c.codigo = COALESCE(:codigo, c.codigo)`, con los demás filtros y sin versiones reemplazadas.
- **Filtros opcionales en JPQL:** `col = COALESCE(:param, col)`, no `(:param IS NULL OR ...)`, que Postgres rechaza ("could not determine data type of parameter").
- **Orden:** `orden=<campo>,<asc|desc>`. Compras: `fecha`, `codigo`, `proveedor`, `total`; productos: solo `nombre`. Sin `orden`, el de siempre (compras: fecha descendente; productos: nombre A–Z). El parámetro llega como texto y lo parsea un record de `application/query` (`OrdenCompra`, `OrdenProducto`) contra una lista blanca (un enum que mapea a la ruta de la entidad: `total` → `totalCentavos`); un campo o sentido desconocido es 400 (`DatoInvalidoException`) y ningún texto del cliente llega a la consulta. La consulta JPQL no tiene `order by` propio: el `Sort` va en el `PageRequest` y Spring Data lo agrega. **Desempate estable:** compras por `codigo` y después `id`; productos por `id`, en el mismo sentido, para que dos páginas nunca repitan ni salteen filas. Proveedor y nombre ordenan sin distinguir mayúsculas (`lower(...)`), y las compras sin proveedor van al final en los dos sentidos (`nulls last`). El costo de un producto **no ordena**: se calcula al leer cada página (§6.3.2), así que la base no puede ordenar por él; tampoco la cantidad de ingredientes.
- **Insumos ordena en el navegador**, a propósito: el listado no está paginado (el conjunto es acotado y el formulario de compra y el editor de recetas necesitan todos), así que ya está entero en el cliente. Ordena por nombre, costo actual (el número que muestra la columna, por kg/l/u) y actualizado; los que no tienen costo o compras van al final en los dos sentidos. El orden vive en la URL (`?orden=costo-desc`) igual que en las listas paginadas.
- **Contrato estricto:** los records de lectura llevan `@NotNull` (también en primitivos) para que springdoc marque los campos como requeridos y los tipos TypeScript generados no sean opcionales.

### 6.3.2 Lecturas entre módulos (productos → abastecimiento)

- **Interfaz pública, implementación interna.** `abastecimiento` expone en su paquete raíz `CostosInsumos` (contrato) y `CostoInsumo` (record propio, nunca la entidad). La implementación, `ConsultaCostosInsumos`, es package-private dentro de `internal/application`, separada de `AbastecimientoService`: atiende a otros módulos y cambia por otros motivos.
- **Un tipo público no puede exponer uno interno.** Por eso `UnidadBase` se movió al paquete raíz de `abastecimiento`. No va a `shared`: es un concepto de abastecimiento; se mueve a `shared` recién cuando dos módulos sin otra relación lo necesiten.
- **Sin JOIN entre módulos.** El listado de productos hace 3 consultas fijas: la página, una proyección liviana de los ingredientes de esa página y **una** llamada en lote a `costosDe`. Lo que se pierde: no se puede ordenar ni filtrar por costo en la base.
- **Sin FK entre módulos:** `receta_ingrediente.insumo_id` no tiene foreign key; el servicio valida existencia y estado con la API.
- **Concurrencia de la receta:** cambiar solo filas hijas no sube la `version` del padre. `Producto.receta_actualizada_en` cambia en cada edición de la receta, así la fila del producto cambia y `@Version` protege toda la receta.

### 6.3.3 Stock (libro de movimientos)

- **Un solo módulo para insumos y empanadas.** `stock` lleva un libro genérico: cada fila tiene un tipo de ítem (`INSUMO` / `PRODUCTO`) y el id del ítem en su módulo, sin clave foránea. Depende de `shared`, `usuarios`, `abastecimiento` y `productos` (`allowedDependencies`); nadie depende de él. Nombres y unidades se piden en lote a las APIs públicas (`CostosInsumos.costosDe`, `RecetasProductos.nombresDe`, `NombresUsuarios.nombresDe`), como en §6.3.2.
- **Movimientos inmutables, saldo como caché.** `movimiento_stock` no se actualiza ni se borra (orden del libro = `id`); `saldo_stock` guarda la suma de los movimientos de cada ítem (sin fila = 0) y se puede reconstruir. Cada movimiento guarda el saldo después de aplicarse.
- **El agregado es el stock de un ítem (`Stock`, tabla `saldo_stock`).** `ingresar`, `egresar`, `egresarHastaCero` y `ajustar` deciden, aplican y **devuelven** el `Movimiento` que lo registra (el tipo sale del signo; `ajustar` sin cambio no devuelve nada); el caso de uso solo lo agrega con `MovimientoRepository.save`. Atajo consciente: el historial nunca se carga como colección, porque solo crece. Cada movimiento recibe un `ContextoMovimiento` (origen, referencia sellada `DeCompra` / `DeLote` / `Ninguna`, motivo, usuario, instante). `egresar` lanza `StockInsuficiente` con los datos (ítem, disponible, pedido) y el texto se arma en un solo lugar (`MensajesStock`). Una cantidad con más de 4 decimales se rechaza. `@Version` en la fila es la segunda red detrás del bloqueo.
- **Casos de uso separados:** `ComandosStock` (comandos manuales, uno o en lista), `Produccion` (ingreso de empanadas con el tilde: coordina el stock del producto y los de sus insumos, ya bloqueados), `ComprasEnStock` (reacciones a las compras), `ConsultasStock` (saldos y movimientos) y `BloqueoDeStock`, dueño del orden de bloqueo. Cada comando es una lista de líneas; si una falla viaja en `ErrorEnLinea` y la capa web decide: los endpoints de lista anteponen "Línea N:", los de un ítem muestran el error tal cual.
- **Restricciones en la base (V12)**, además de las del código: clave foránea compuesta `movimiento_stock (tipo_item, item_id)` → `saldo_stock` (no hay movimiento sin su stock); `CHECK` del signo (`INGRESO` ⇒ `cantidad > 0`, `EGRESO` ⇒ `cantidad <= 0`; 0 solo cuando el piso cortó); `CHECK` de los orígenes válidos; índice único parcial `(compra_id, item_id, origen) WHERE compra_id IS NOT NULL` (una compra mueve cada insumo una vez por origen).
- **Las compras mueven el stock con eventos sincrónicos, a propósito.** `AbastecimientoService` publica `CompraRegistrada`, `CompraAnulada` y `CompraCorregida` (records del paquete raíz con `CantidadInsumo` en unidad base) después de `saveAndFlush`, dentro de su transacción; `ComprasEnStock` los escucha con un `@EventListener` común, **no** `@ApplicationModuleListener` (§6.4): si el stock falla, la compra se revierte. Una edición sin cambios no publica nada. Hoy stock es el único consumidor y una compra sin su movimiento sería un libro que miente, así que la atomicidad vale más que el desacople. **Disparador para pasar a `@ApplicationModuleListener`** (asíncrono, con registro de publicación): que aparezca un **segundo consumidor** de los eventos de compra (por ejemplo `finanzas`) o el **bot del dueño**, porque entonces un consumidor lento o caído no puede frenar ni revertir la compra. Ese cambio exige que stock sea idempotente por evento (el índice único de V12 ya impide contar dos veces una compra) y aceptar consistencia eventual en el saldo.
- **Reglas:** registrar = un `INGRESO` por línea; anular = egresos inversos; corregir = **un movimiento neto por insumo** (nueva − anterior; 0 no genera movimiento). Anular y corregir son lo único que corta en cero (`egresarHastaCero`): el movimiento guarda lo aplicado en `cantidad` y lo pedido en `solicitada`. El egreso manual y el ingreso de empanadas con "Usar insumos actuales" no cortan: si no alcanza, 409 y no se guarda nada. El ajuste recibe el número contado y el saldo que vio el usuario; si el saldo cambió, 409. Agregar stock a un producto sin receta es 409; las cantidades de empanadas son enteras (400 si no).
- **Orden de bloqueo:** antes de modificar, se crean las filas de saldo que falten (`INSERT … ON CONFLICT DO NOTHING`) y se bloquean con `PESSIMISTIC_WRITE`, **siempre productos antes que insumos y por id ascendente**, así dos operaciones simultáneas nunca se esperan en cruz.
- **API (`/api/stock`, solo `DUENIO`):** `GET /saldos?tipo=&ids=` (con `ids`, exactamente un elemento por id pedido, 0 si nunca se movió; sin `ids`, los ítems con fila), `GET /movimientos?tipo=&itemId=&movimiento=&pagina=&tamanio=` (paginado, más nuevos primero), `POST /insumos/{id}/egresos`, `PUT /insumos/{id}` (ajuste), `POST /productos/{id}/ingresos`, `POST /productos/{id}/egresos`, `PUT /productos/{id}` (ajuste). Los comandos devuelven el saldo resultante.

### 6.3.4 Idempotencia de los comandos (`Idempotency-Key`)

- **Por qué.** "Si una persona aprieta 15 veces el botón de guardar compra igualmente se debería mandar una única compra" (dueño). Un doble clic, un reintento después de un corte de red o una respuesta que no llegó no pueden registrar dos compras ni mover el stock dos veces. Deshabilitar el botón no alcanza: el pedido puede haber llegado aunque la respuesta no.
- **Cómo.** Mecanismo transversal en `shared/idempotencia`, no repetido por servicio: la anotación `@Idempotente` en el método del controller y un `MethodInterceptor` de Spring AOP (advisor de infraestructura; AspectJ no está en el classpath). El encabezado `Idempotency-Key` (UUID) es **obligatorio**: sin él o con algo que no es un UUID, 400. El interceptor abre la transacción alrededor del controller (los `@Transactional` de los servicios se suman a ella) y **primero** inserta la clave en `idempotencia` (V13: `clave`, `usuario_id`, `operacion` = método + plantilla de ruta, `hash_cuerpo` = SHA-256 de la ruta concreta y el JSON canónico del cuerpo, `estado_http`, `respuesta jsonb`, `creada_en`; clave primaria `(usuario_id, clave)`), con `ON CONFLICT DO NOTHING`. Después corre el comando y guarda la respuesta en la misma transacción.
- **Qué pasa con una clave repetida.** Si ya existe, no se ejecuta nada y se responde lo guardado (el mismo 201 con el mismo JSON, o el mismo 204). Si la primera todavía está corriendo, la segunda espera en el índice único hasta que termine y responde lo mismo. **Los errores no se guardan:** si el comando falla, la transacción se revierte con la clave y el reintento se ejecuta normalmente (por ejemplo, un 409 por falta de stock que se reintenta después de cargarlo). La misma clave con otro cuerpo, otra compra u otro endpoint es **422** "La clave de idempotencia ya se usó para otro pedido". Para el hash, los decimales se normalizan sin ceros finales ni exponente (`5`, `5.0`, `5.00` y `5E+0` son el mismo envío; `6` y `6.3` no, porque nada se redondea); el cuerpo que recibe el comando y la respuesta guardada no cambian. La clave es de cada usuario: es la identidad del envío, no el cuerpo (dos compras iguales con claves distintas son dos compras).
- **Endpoints.** `POST /api/compras`, `POST /api/compras/{id}/corregir`, `POST /api/compras/{id}/anular`, `POST /api/insumos`, `POST /api/insumos/{id}/desactivar` y `/reactivar`, `POST /api/productos`, `POST /api/productos/{id}/desactivar` y `/reactivar`, todos los `POST` de `/api/stock` (de un ítem y en lista) y los ajustes `PUT /api/stock/insumos/{id}` y `PUT /api/stock/productos/{id}`: repetir un ajuste respondería un 409 falso ("el stock cambió mientras editabas"). Los `PUT` de nombre y receta y el `DELETE` de receta no la llevan: ya los protege la `version` del registro. El contrato OpenAPI declara el encabezado como requerido en cada operación anotada.
- **24 horas.** Una clave vale 24 h; vencida, vale como nueva (se borra al reusarla) y un `@Scheduled` diario (04:00, hora del local) borra las vencidas.
- **Frontend.** `src/api/idempotencia.ts`, usado por `apiFetch({ idempotente: true })` en cada mutación de esos endpoints: la clave pertenece a un envío (método, ruta y cuerpo), se crea al apretar Guardar, se reusa mientras ese mismo envío se repite sin cambios y sin éxito (doble clic, error de red, sin respuesta) y se olvida después de un éxito; cambiar el formulario cambia el cuerpo y da otra clave.

### 6.4 Eventos

- **Excepción deliberada, el stock:** los eventos de compra se escuchan con un `@EventListener` sincrónico dentro de la transacción de la compra (§6.3.3), porque la compra y su movimiento de stock tienen que guardarse juntos o no guardarse.
- **En proceso** con `@ApplicationModuleListener`: es transaccional y asíncrono, y el **registro de publicación de eventos** guarda el evento hasta que el listener termina bien, siguiendo el patrón *transactional outbox*, así que no se pierde aunque un listener falle. Requiere el starter JPA o JDBC de Modulith.
- **Todo lo que no se puede perder** (mensajes entrantes de WhatsApp, webhooks de pago) pasa **además** por el **inbox en Postgres**: se guarda crudo, se marca `PENDIENTE` y un worker lo procesa con `SELECT … FOR UPDATE SKIP LOCKED`, con reintentos.
- **Tareas diferidas** (cerrar conversaciones inactivas, recordatorios): columna `ejecutar_en` y un `@Scheduled` que levanta pendientes. Una sola instancia, no hace falta nada más.

## 7. Puertos y adaptadores

| Puerto | Adaptador inicial | Reemplazo posible |
|---|---|---|
| `MensajeriaPort` (texto, botones, listas, plantillas) | WhatsApp Cloud API | Otro proveedor o un fake en tests |
| `InterpretePedidoPort` (texto + menú → pedido propuesto) | LLM | Otro modelo, reglas, o un fake en tests |
| `InterpreteComandoDuenoPort` (texto → acción propuesta) | LLM | Idem |
| `PagosPort` (crear link, consultar pago) | Mercado Pago | Otro medio |
| `ImportadorVentasCanalPort` (archivo → resumen diario) | CSV de PedidosYa, si el portal lo exporta | Integración por API (backlog) |
| `Clock` (JDK) | Reloj del sistema | Reloj fijo en tests |
| `BackupStoragePort` | Almacenamiento externo | Otro proveedor |

## 8. Modelo de datos

Implementado hoy (V1–V15): `event_publication`, `spring_session*`, `usuario`, `canal`, `configuracion`, `insumo`, `compra` y `compra_item` (V5–V8), `producto`, `receta` y `receta_ingrediente` (V9), `saldo_stock` y `movimiento_stock` (V10–V12), la idempotencia de los comandos (V13), `tarifa`, `producto_tarifa`, `combo` y `combo_tarifa` (V14), `costo_fijo` y `costo_fijo_monto` (V15); el resto de las tablas es el diseño previsto. Las claves primarias son `bigint GENERATED BY DEFAULT AS IDENTITY`.

Convenciones: **dinero en centavos (`bigint` / `long`)**, **costos unitarios de insumos en `numeric(18,6)`** (un gramo de sal no entra en centavos enteros) calculados con `BigDecimal` y redondeados al final, fechas en UTC (`timestamptz`), historial **append-only**, borrado lógico con `activo` o `anulado`.

```dbml
Enum rol_usuario { DUENIO EMPLEADO }
Enum tipo_entrega { RETIRO DELIVERY }
Enum estado_pedido { POR_REVISAR PENDIENTE EN_PREPARACION LISTO ENTREGADO CANCELADO }
Enum tipo_evento_pedido { CREADO CAMBIO_ESTADO EDITADO PAGO_REGISTRADO PAGO_ANULADO NOTA }
Enum metodo_pago { EFECTIVO TRANSFERENCIA MERCADO_PAGO }
Enum estado_pago { PENDIENTE CONFIRMADO ANULADO }
Enum estado_conversacion { ARMANDO_PEDIDO CONFIRMANDO ESPERANDO_PAGO DERIVADA_A_HUMANO CERRADA }
Enum direccion_mensaje { ENTRANTE SALIENTE }
Enum estado_proceso { PENDIENTE PROCESANDO PROCESADO ERROR }
Enum unidad_base { GRAMO MILILITRO UNIDAD }
Enum origen_compra { MANUAL ASISTENTE }
Enum categoria_gasto { SERVICIOS ALQUILER SUELDOS MANTENIMIENTO PUBLICIDAD IMPUESTOS OTROS }
Enum origen_registro { MANUAL ASISTENTE IMPORTACION }
Enum estado_accion { PROPUESTA CONFIRMADA RECHAZADA DESHECHA EXPIRADA }

// ---------- Accesos y configuración ----------
Table usuario {
  id bigint [pk, increment]
  nombre text [not null]
  email text [not null, unique]
  password_hash text [not null, note: 'BCrypt coste 12; nunca se expone por la API']
  rol rol_usuario [not null, note: 'varchar + CHECK en la migración V3']
  activo boolean [not null, default: true]
  creado_en timestamptz [not null]
  actualizado_en timestamptz [not null]
}

Table numero_autorizado {
  id bigint [pk, increment]
  telefono text [not null, unique, note: 'lista blanca para el asistente del dueño']
  usuario_id bigint [not null]
  activo boolean [not null, default: true]
}

Table canal {
  id bigint [pk, increment]
  codigo text [not null, unique, note: 'WHATSAPP, TELEFONO, MOSTRADOR, PEDIDOSYA']
  nombre text [not null]
  comision_bps integer [not null, default: 0, note: 'puntos básicos: 2500 = 25%']
  activo boolean [not null, default: true]
}

Table configuracion {
  clave text [pk]
  valor jsonb [not null, note: 'horarios, textos del bot, acepta_delivery, etc.; hoy finanzas.dias_abiertos (1 a 7; sin fila = 6)']
  actualizado_en timestamptz [not null]
}

// ---------- Catálogo y costeo ----------
// Módulo productos (V9, implementado): el producto es la empanada; lo que se vende es otra cosa (catálogo).
Table producto {
  id bigint [pk, increment]
  nombre text [not null, note: 'único sin distinguir mayúsculas: índice sobre lower(nombre)']
  activo boolean [not null, default: true]
  receta_actualizada_en timestamptz [note: 'también hace cambiar la fila, así version protege la receta']
  version bigint [not null, default: 0]
  creado_en timestamptz [not null]
  actualizado_en timestamptz [not null]
}

Table receta {
  producto_id bigint [pk, note: 'uno a uno con producto (@MapsId)']
  rinde integer [not null, note: 'empanadas por tanda; 1 si se carga por empanada']
}

Table receta_ingrediente {
  id bigint [pk, increment]
  producto_id bigint [not null]
  insumo_id bigint [not null, note: 'de abastecimiento, SIN foreign key: los módulos no se meten en las tablas de otros']
  cantidad numeric(18,4) [not null, note: 'BRUTA (lo que sale de la bolsa), en unidad base: la merma ya está adentro']

  indexes { (producto_id, insumo_id) [unique] }
}

// Módulo catalogo (V14, implementado): a cuánto se vende la empanada. Solo hay precio por unidad:
// la docena es × 12 y la media × 6; los descuentos existen solo como combos.
Table tarifa {
  id bigint [pk, increment]
  nombre text [not null, note: 'único sin distinguir mayúsculas: índice sobre lower(nombre)']
  precio_unidad bigint [note: 'centavos, > 0; nulo solo en Común hasta que el dueño lo cargue']
  comun boolean [not null, default: false, note: 'a lo sumo una (índice único parcial); Común se crea en V14 y siempre está activa']
  activo boolean [not null, default: true]
  version bigint [not null, default: 0]
  creado_en timestamptz [not null]
  actualizado_en timestamptz [not null]
}

Table producto_tarifa {
  producto_id bigint [pk, note: 'de productos, SIN foreign key; sin fila = Común']
  tarifa_id bigint [not null]
}

Table combo {
  id bigint [pk, increment]
  nombre text [not null, note: 'único sin distinguir mayúsculas']
  cantidad integer [not null, note: 'empanadas del combo, > 0']
  precio bigint [not null, note: 'centavos, > 0']
  activo boolean [not null, default: true]
  version bigint [not null, default: 0]
  creado_en timestamptz [not null]
  actualizado_en timestamptz [not null]
}

Table combo_tarifa {
  combo_id bigint [not null]
  tarifa_id bigint [not null, note: 'tarifas que admite ("con lomo" = Común + Lomo)']

  indexes { (combo_id, tarifa_id) [pk] }
}

Table insumo {
  id bigint [pk, increment]
  nombre text [not null, note: 'único sin distinguir mayúsculas: índice sobre lower(nombre)']
  unidad_base unidad_base [not null]
  costo_unitario numeric(18,6) [note: 'caché derivada: centavos por unidad base de la última compra válida (por fecha); null sin compras']
  costo_actualizado_en timestamptz
  activo boolean [not null, default: true]
  version bigint [not null, default: 0, note: 'optimistic locking']
  creado_en timestamptz [not null]
  actualizado_en timestamptz [not null]
  // alias (R2) y stock_minimo (R4) se agregan cuando haga falta; el stock vive en el módulo stock (saldo_stock)
}

// Previsto, NO implementado: el costo hoy se calcula al leer. Solo hace falta si se quiere
// historial de costos o alertas de margen (flujo 9.3).
Table receta_costo_historial {
  id bigint [pk, increment]
  receta_id bigint [not null]
  costo_por_unidad numeric(18,6) [not null]
  compra_id bigint
  calculado_en timestamptz [not null]
}

// ---------- Abastecimiento y gastos ----------
Table compra {
  id bigint [pk, increment]
  fecha date [not null, note: 'cuándo se compró; distinto de creado_en (cuándo se cargó)']
  proveedor text
  origen origen_compra [not null]
  anulada boolean [not null, default: false]
  registrada_por bigint [not null]
  creado_en timestamptz [not null]
  actualizado_en timestamptz [not null]
  // el total se calcula sumando los ítems
}

Table compra_item {
  id bigint [pk, increment]
  compra_id bigint [not null]
  insumo_id bigint [not null]
  cantidad numeric(18,4) [not null, note: 'ya convertida a la unidad base; > 0']
  costo_centavos bigint [not null, note: 'costo total de la línea; > 0']

  indexes { (compra_id, insumo_id) [unique] }
}

Table gasto {
  id bigint [pk, increment]
  categoria categoria_gasto [not null]
  descripcion text
  monto_centavos bigint [not null]
  fecha date [not null]
  periodo_desde date
  periodo_hasta date
  origen origen_registro [not null]
  registrado_por bigint
  anulado boolean [not null, default: false]
}

// ---------- Stock (V10–V12, implementado): un libro para insumos y empanadas ----------
Table saldo_stock {
  tipo_item text [not null, note: 'INSUMO o PRODUCTO']
  item_id bigint [not null, note: 'insumo o producto, SIN foreign key (otro módulo)']
  cantidad numeric(18,4) [not null, note: 'caché: suma de los movimientos; >= 0. Sin fila = 0']
  version bigint [not null, default: 0, note: '@Version (V12), segunda red detrás del bloqueo']

  indexes { (tipo_item, item_id) [pk] }
}

Table movimiento_stock {
  id bigint [pk, increment, note: 'orden del libro; las filas nunca se actualizan ni se borran']
  tipo_item text [not null, note: 'INSUMO o PRODUCTO']
  item_id bigint [not null]
  tipo text [not null, note: 'INGRESO (cantidad > 0) o EGRESO (cantidad <= 0), CHECK en V12; un ajuste es INGRESO o EGRESO con origen AJUSTE (V11)']
  origen text [not null, note: 'CHECK (V12): COMPRA, ANULACION_COMPRA, CORRECCION_COMPRA, EGRESO_MANUAL, AJUSTE, PRODUCCION, INGRESO_MANUAL, CONSUMO_PRODUCCION']
  cantidad numeric(18,4) [not null, note: 'con signo, lo aplicado de verdad']
  solicitada numeric(18,4) [note: 'con signo, lo pedido cuando el piso en cero lo cortó (anular/corregir compra); si no, null']
  saldo numeric(18,4) [not null, note: 'saldo después del movimiento; >= 0']
  compra_id bigint [note: 'sin foreign key']
  compra_codigo text [note: 'CO-12, copia del código']
  lote_id bigint [note: 'egreso de insumo causado por un ingreso de empanadas']
  motivo text
  registrado_por bigint [not null, note: 'usuario, sin foreign key']
  registrado_en timestamptz [not null]

  indexes {
    (tipo_item, item_id, id) [note: 'id DESC']
    (tipo_item, id) [note: 'id DESC']
    (compra_id, item_id, origen) [unique, note: 'parcial: WHERE compra_id IS NOT NULL (V12)']
  }
}

// ---------- Finanzas (sensible: solo DUENIO) ----------
// Módulo finanzas (V15, implementado): lo que el local paga venda o no venda. Los sueldos son
// costos fijos de la categoría SUELDOS (uno por persona); la ficha de empleado queda para después.
Enum frecuencia_costo { SEMANAL QUINCENAL MENSUAL BIMESTRAL ANUAL }

Table costo_fijo {
  id bigint [pk, increment]
  concepto text [not null, note: 'único sin distinguir mayúsculas: índice sobre lower(concepto)']
  categoria categoria_gasto [not null]
  frecuencia frecuencia_costo [not null, note: 'el monto se carga como se paga']
  activo boolean [not null, default: true, note: 'los inactivos no cuentan en los totales']
  version bigint [not null, default: 0]
  creado_en timestamptz [not null]
  actualizado_en timestamptz [not null]
}

// Filas inmutables: cambiar el monto agrega una; el actual es la última con vigente_desde <= hoy.
Table costo_fijo_monto {
  id bigint [pk, increment]
  costo_fijo_id bigint [not null, ref: > costo_fijo.id, note: 'ON DELETE CASCADE']
  monto_centavos bigint [not null, note: '> 0']
  vigente_desde date [not null, note: 'nunca futura']
  creado_en timestamptz [not null]

  indexes { (costo_fijo_id, vigente_desde) [unique] }
}

// ---------- Operación ----------
Table cliente {
  id bigint [pk, increment]
  telefono text [not null, unique]
  nombre text
  creado_en timestamptz [not null]
  actualizado_en timestamptz [not null]
}

Table jornada {
  id bigint [pk, increment]
  abierta_en timestamptz [not null]
  cerrada_en timestamptz
  abierta_por bigint [not null]
  cerrada_por bigint
}

Table pedido {
  id bigint [pk, increment]
  jornada_id bigint [not null]
  numero integer [not null, note: 'visible para el equipo, secuencial dentro de la jornada']
  cliente_id bigint
  nombre_contacto text
  telefono_contacto text
  canal_id bigint [not null]
  comision_bps_aplicada integer [not null, default: 0, note: 'snapshot de la comisión del canal']
  tipo_entrega tipo_entrega [not null, default: 'RETIRO']
  direccion_entrega text
  horario_retiro timestamptz [note: 'null = lo antes posible']
  estado estado_pedido [not null]
  subtotal_centavos bigint [not null]
  total_centavos bigint [not null]
  notas text
  conversacion_id bigint
  creado_por bigint [note: 'null si lo creó el bot']
  version integer [not null, default: 0, note: 'optimistic locking']
  creado_en timestamptz [not null]
  actualizado_en timestamptz [not null]

  indexes {
    (jornada_id, numero) [unique]
    estado
    creado_en
  }
}

Table pedido_item {
  id bigint [pk, increment]
  pedido_id bigint [not null]
  producto_id bigint [not null]
  nombre_producto text [not null, note: 'snapshot']
  cantidad integer [not null]
  precio_unitario_centavos bigint [not null, note: 'snapshot']
  costo_unitario_centavos bigint [note: 'snapshot del costo de receta, para margen histórico']
  notas text
}

Table pedido_evento {
  id bigint [pk, increment]
  pedido_id bigint [not null]
  tipo tipo_evento_pedido [not null]
  estado_anterior estado_pedido
  estado_nuevo estado_pedido
  usuario_id bigint [note: 'null = sistema o bot']
  detalle jsonb
  creado_en timestamptz [not null]
}

Table pago {
  id bigint [pk, increment]
  pedido_id bigint [not null]
  metodo metodo_pago [not null]
  monto_centavos bigint [not null]
  estado estado_pago [not null]
  referencia_externa text [unique]
  registrado_por bigint
  creado_en timestamptz [not null]
  actualizado_en timestamptz [not null]
}

Table resumen_canal_externo {
  id bigint [pk, increment]
  canal_id bigint [not null]
  fecha date [not null]
  cantidad_pedidos integer [not null]
  ventas_brutas_centavos bigint [not null]
  comision_centavos bigint [not null]
  neto_centavos bigint [not null]
  origen origen_registro [not null]
  cargado_por bigint

  indexes { (canal_id, fecha) [unique] }
}

// ---------- Mensajería, bots y auditoría ----------
Table conversacion {
  id bigint [pk, increment]
  cliente_id bigint [not null]
  estado estado_conversacion [not null]
  contexto jsonb [not null, note: 'borrador del pedido y datos del flujo']
  intentos_fallidos integer [not null, default: 0]
  ultima_actividad_en timestamptz [not null]
  creado_en timestamptz [not null]
}

Table mensaje {
  id bigint [pk, increment]
  conversacion_id bigint
  numero_origen text [not null]
  direccion direccion_mensaje [not null]
  wa_message_id text [unique, note: 'clave de idempotencia']
  tipo text [not null]
  contenido text
  payload jsonb
  estado estado_proceso [not null, default: 'PENDIENTE']
  intentos integer [not null, default: 0]
  ejecutar_en timestamptz [not null]
  creado_en timestamptz [not null]

  indexes { (estado, ejecutar_en) }
}

Table asistente_accion {
  id bigint [pk, increment]
  usuario_id bigint [not null]
  mensaje_id bigint
  accion jsonb [not null, note: 'acción propuesta, validada']
  estado estado_accion [not null]
  resultado_ref text [note: 'ej. compra:123']
  creado_en timestamptz [not null]
  resuelta_en timestamptz
}

Ref: numero_autorizado.usuario_id > usuario.id
Ref: producto_tarifa.tarifa_id > tarifa.id
// producto_tarifa.producto_id -> producto.id: referencia lógica entre módulos, sin FK (se valida con RecetasProductos)
Ref: combo_tarifa.combo_id > combo.id [delete: cascade]
Ref: combo_tarifa.tarifa_id > tarifa.id
Ref: receta.producto_id - producto.id
Ref: receta_ingrediente.producto_id > receta.producto_id
// receta_ingrediente.insumo_id -> insumo.id: referencia lógica entre módulos, sin FK (se valida con CostosInsumos)
Ref: receta_costo_historial.receta_id > receta.producto_id
Ref: receta_costo_historial.compra_id > compra.id
Ref: compra_item.compra_id > compra.id
Ref: compra_item.insumo_id > insumo.id
Ref: compra.registrada_por > usuario.id
Ref: gasto.registrado_por > usuario.id
Ref: movimiento_stock.lote_id > movimiento_stock.id
Ref: movimiento_stock.(tipo_item, item_id) > saldo_stock.(tipo_item, item_id) // V12: no hay movimiento sin su stock
Ref: jornada.abierta_por > usuario.id
Ref: jornada.cerrada_por > usuario.id
Ref: pedido.jornada_id > jornada.id
Ref: pedido.cliente_id > cliente.id
Ref: pedido.canal_id > canal.id
Ref: pedido.conversacion_id > conversacion.id
Ref: pedido.creado_por > usuario.id
Ref: pedido_item.pedido_id > pedido.id
Ref: pedido_item.producto_id > producto.id
Ref: pedido_evento.pedido_id > pedido.id
Ref: pedido_evento.usuario_id > usuario.id
Ref: pago.pedido_id > pedido.id
Ref: pago.registrado_por > usuario.id
Ref: resumen_canal_externo.canal_id > canal.id
Ref: conversacion.cliente_id > cliente.id
Ref: mensaje.conversacion_id > conversacion.id
Ref: asistente_accion.usuario_id > usuario.id
Ref: asistente_accion.mensaje_id > mensaje.id
```

Podés pegar el bloque en dbdiagram.io para ver el diagrama.

### 8.1 Decisiones de datos
- **Dos escalas de dinero:** totales y precios en centavos (`long`); costos unitarios de insumos en `numeric(18,6)` y `BigDecimal`. Se redondea una sola vez, al final de la cuenta.
- **Unidad base:** todo insumo se guarda en gramos, mililitros o unidades. Al comprar se convierte (1 kg = 1.000 g; un paquete de 25 tapas = 25 unidades).
- **Último costo de compra** (costo de reposición) como costo actual del insumo, con **historial** para promedios. Con inflación, el costo actual es el que importa para fijar precios. "La última" se decide por `compra.fecha` (y por `id` si hay empate), así un ticket viejo cargado tarde no pisa el costo de una compra más nueva; anular una compra recalcula el costo desde el historial. FIFO y promedio ponderado se descartaron porque necesitan un stock exacto; el libro de stock (§6.3.3) depende de lo que se cargue y se cuente, así que no alcanza para costear.
- **El costo del insumo es una caché:** solo lo escriben los casos de uso de `abastecimiento`, en la misma transacción que la compra, con `SELECT … FOR UPDATE` sobre los insumos afectados; `CostoVigente` (función pura) lo puede reconstruir siempre desde las compras.
- **Snapshots en el pedido:** precio, nombre, comisión del canal y **costo** del producto. Así el margen histórico no cambia si después cambian precios o costos.
- **Historial de estados append-only** (`pedido_evento`) y **registro de acciones del asistente** (`asistente_accion`). Deshacer no borra: crea un movimiento inverso.
- **Jornada:** una noche que cruza la medianoche es una sola; "ventas de hoy" no es `fecha = hoy`.
- **Número visible por jornada:** asignarlo dentro de la transacción; el índice único es la red de seguridad.
- **Zona horaria:** guardar UTC y calcular jornadas y horarios con `ZoneId` de `America/Argentina/Buenos_Aires`.
- **Teléfonos argentinos:** el "9" de los móviles (`549…` vs `54…`) ha dado diferencias entre el webhook y el envío; normalizá el teléfono en **un único lugar** y probalo temprano.
- **Datos sensibles:** `costo_fijo` y `costo_fijo_monto` (y una futura ficha de empleado) solo accesibles al `DUENIO`, y **nunca** expuestos por el asistente de WhatsApp.
- **Retención:** `mensaje.payload` crece rápido; definí cuánto se conserva.

### 8.2 Cálculos de dominio (funciones puras con tests)

- **Cantidad bruta** de un ingrediente: `neta ÷ (1 − merma)`.
- **Costo de una tanda** = Σ `cantidad bruta × costo unitario`. **Costo por empanada** = costo de la tanda ÷ `rinde_unidades`. **Costo por docena** = costo por empanada × 12.
- **Cuántas empanadas salen con el stock:** el **mínimo** entre los ingredientes de `stock ÷ cantidad por empanada`; el ingrediente que da el mínimo es el **limitante**.
- **Totales de costos fijos** (`Frecuencia`, `TotalFijo`, en `finanzas`): cada monto se pasa a centavos por año exactos (semanal × 52, quincenal × 24, mensual × 12, bimestral × 6, anual × 1); por semana = anual ÷ 52 y por mes = anual ÷ 12, redondeados una sola vez al final (HALF_EVEN), nunca línea por línea. Solo cuentan los costos activos con su monto actual.
- **Equilibrio semanal** (`CalculadoraEquilibrio`, en `finanzas`) = fijos por semana ÷ margen de contribución por empanada (de `MargenesProductos`), redondeado **hacia arriba** a empanadas enteras. Se muestra en docenas por semana (÷ 12) y por día (÷ 12 ÷ días abiertos), las dos desde las empanadas enteras, con 1 decimal. Mientras no hay ventas es un **rango**: el producto que más deja da el mínimo y el que menos el máximo (empate: el primero por nombre). Sin precio o sin costo completo, el producto queda fuera y se nombra; si alguno deja ≤ 0, el máximo es "no se cubre" y se nombra. Sin costos fijos, los dos extremos son 0. Con ventas, se calculará con la mezcla real.
- **Margen por canal** = precio − costo − comisión del canal.
- **Calculadora de precios** (`CalculadoraPrecios`, en `catalogo`): todo es una surtida. Fuera de los combos, el precio es Σ `cantidad × precio por unidad` de la tarifa de cada producto (Común si no tiene otra); la docena es × 12 y la media docena × 6, sin precio propio. Un combo cobra su precio fijo si la cantidad coincide y todas las empanadas son de tarifas que admite. Todo en centavos enteros: no hay redondeo.
- **Margen de contribución** = precio − costo por empanada (sin gastos fijos), por unidad, media docena y docena; sin precio o con costo incompleto no hay número. El de un combo es un **rango**: `precio − cantidad × costo del gusto admitido más caro` a `precio − cantidad × costo del más barato`. El margen real sale de las ventas.

## 9. Flujos clave

### 9.1 Mensaje de un cliente (R3)
1. Meta llama al webhook. Se valida la firma `X-Hub-Signature-256`: el cuerpo se recibe como `byte[]`, se calcula HMAC-SHA256 con el App Secret y se compara en tiempo constante con `MessageDigest.isEqual`; recién después se parsea el JSON.
2. Se guarda el mensaje crudo con `wa_message_id` único (idempotencia) y estado `PENDIENTE`. Se responde `200`.
3. Un worker toma pendientes con `SKIP LOCKED`, identifica si el número es el **dueño** (→ flujo `asistente`) o un **cliente** (→ `conversaciones`).
4. La máquina de estados decide la acción. Si hay que interpretar texto, llama al puerto del LLM.
5. Se **valida** el resultado: productos existentes y disponibles, cantidades razonables, horario válido, sin ambigüedades.
6. La respuesta al cliente sale de **plantillas del código**, no del modelo.
7. Al confirmar, se crea el pedido (con precio y costo congelados), se registra el evento y se publica `pedido.creado`; el tablero lo recibe por SSE.

### 9.2 Comando del dueño (R2)
1. Mensaje recibido de un número de la **lista blanca** ("100 tapas 15000 pesos").
2. El intérprete devuelve una acción propuesta: tipo, insumo, cantidad, unidad, monto, y si es total o por unidad.
3. Validaciones: el insumo existe (por alias), el precio por unidad se compara con el **último precio** y avisa si se aleja mucho (evita un cero de más).
4. El bot responde con un resumen y **botones** (Confirmar, Corregir, Cancelar). Se guarda `asistente_accion` en estado `PROPUESTA`.
5. Al confirmar, se registra la compra, se actualiza el costo del insumo y se publica `compra.registrada`.
6. **Deshacer** dentro de un tiempo límite crea el movimiento inverso.

### 9.3 Compra → costos → alerta (inflación)
> **Estado (2026-11-04):** hoy no hay eventos de costo. `productos` calcula el costo de cada empanada **al leer**, pidiéndole a `abastecimiento` los costos vigentes en lote (`CostosInsumos.costosDe`), así que nunca queda desactualizado. El flujo de abajo sigue siendo el plan para cuando exista algo a qué **reaccionar** (alertas de margen con precios de venta); recién ahí aparecen el evento y el historial.

`compra.registrada` → `abastecimiento` actualiza `costo_unitario_actual` → `insumo.costo_cambiado` → `recetas` recalcula y guarda historial → `receta.costo_cambiado` → `finanzas` compara con el precio de venta; si el margen cae por debajo de un umbral configurable, publica `alerta_margen.generada` → el `asistente` le avisa al dueño ("la carne subió 8%, tu margen por docena de lomo pasó de $A a $B"). Como el dueño acaba de escribir, la respuesta cae dentro de la ventana de 24 horas.

## 10. Máquinas de estado

### Pedido
```
POR_REVISAR ──aprobar──► PENDIENTE ──► EN_PREPARACION ──► LISTO ──► ENTREGADO
     │                      │                │               │
     └──rechazar──► CANCELADO ◄─────────cancelar──────────────┘
```
- Pedidos manuales nacen `PENDIENTE`; los del bot, `POR_REVISAR` (o `PENDIENTE` con autoaprobación).
- `ENTREGADO` y `CANCELADO` son terminales. Si se reactiva el delivery, se agrega `EN_CAMINO`.
- Las transiciones inválidas las rechaza el dominio, no la pantalla.

### Conversación con el cliente
| Estado | Evento | Acción | Siguiente |
|---|---|---|---|
| (ninguna) | Primer mensaje | Bienvenida, aviso de privacidad, interpretar | `ARMANDO_PEDIDO` |
| `ARMANDO_PEDIDO` | Falta información o ambigüedad | Preguntar | `ARMANDO_PEDIDO` |
| `ARMANDO_PEDIDO` | Pedido completo | Resumen y total | `CONFIRMANDO` |
| `CONFIRMANDO` | Confirma | Crear pedido | `ESPERANDO_PAGO` o `CERRADA` |
| `CONFIRMANDO` | Corrige | Reinterpretar | `ARMANDO_PEDIDO` |
| `CONFIRMANDO` | Cancela | Descartar borrador | `CERRADA` |
| `ESPERANDO_PAGO` | Pago confirmado | Avisar | `CERRADA` |
| cualquiera | Pide una persona, mensaje no soportado o fallos repetidos | Alertar en el tablero | `DERIVADA_A_HUMANO` |
| cualquiera | Inactividad | Cerrar | `CERRADA` |

### Acción del asistente
`PROPUESTA` → `CONFIRMADA` | `RECHAZADA` | `EXPIRADA`; desde `CONFIRMADA` → `DESHECHA`.

## 11. IA: intérpretes y seguridad

**Dos intérpretes, dos flujos, dos conjuntos de capacidades.** El flujo de clientes **no tiene acceso** a nada de compras, costos o configuración; solo puede proponer un pedido. El flujo del dueño solo se activa para números de la lista blanca.

**Salida del intérprete de pedidos (validada contra un esquema):**
```json
{
  "intencion": "nuevo_pedido | modificar | consulta | confirmar | cancelar | otro",
  "items": [{ "producto_id": 12, "cantidad": 6, "notas": "bien cocidas" }],
  "horario_retiro": "HH:mm | null",
  "ambiguedades": ["no queda claro si 'de pollo' es pollo o pollo y cebolla"]
}
```

**Reglas**
- El modelo **solo devuelve JSON**. Las respuestas al usuario salen de plantillas del código. Si el modelo no puede hablar, nadie puede usar el bot como un chat de IA gratis.
- **Entrada no confiable:** todo texto de cliente (y también del dueño, si pega mensajes de terceros) pasa por esquema y validaciones antes de ejecutar algo. Es la defensa contra *prompt injection*.
- Los precios salen del catálogo; el modelo no los fija.
- **No autoapruebes por la "confianza" que declara el modelo.** Usá reglas: ítems existentes y disponibles, cantidades en rango, sin ambigüedades, horario válido.
- Ante la duda: preguntar. Si el LLM falla o no responde: derivar a una persona.
- **Límites de abuso:** mensajes por hora y por día por teléfono, largo máximo del mensaje, presupuesto de tokens por conversación, respuesta fija fuera de tema y derivación tras varios intentos.
- **Tope de gasto** mensual en la consola del proveedor del LLM y alerta de consumo anormal.
- **Evaluación:** dos conjuntos de mensajes reales con su salida esperada (clientes y dueño), que se corren antes de cambiar el prompt o el modelo.
- Mantené el bot acotado al negocio: la política de Meta para proveedores de IA apunta a asistentes de propósito general.

## 12. Seguridad

- **Webhooks** (Meta y Mercado Pago): rutas públicas con verificación de firma, idempotencia y CSRF desactivado solo en esas rutas.
- **Panel:** login local con email y contraseña. Sesión en Postgres (Spring Session JDBC) con cookie `SESSION` `httpOnly`, `SameSite=Lax`, 30 días y `Secure` en producción; CSRF con `XSRF-TOKEN` (cookie legible por JS, token en memoria en el SPA); roles `DUENIO` y `EMPLEADO` aplicados por ruta en `SecurityConfig` (`hasRole`); `@PreAuthorize` queda para reglas por método cuando hagan falta.
- **Contraseñas:** hash BCrypt con coste 12. El hash nunca se devuelve por la API ni se escribe en logs.
- **Primer dueño:** se crea con `BOOTSTRAP_OWNER_EMAIL` / `BOOTSTRAP_OWNER_PASSWORD` solo si la tabla `usuario` está vacía; nunca con un dato en el repositorio.
- **Datos sensibles** (sueldos y costos fijos): solo `DUENIO`, y fuera del alcance del asistente por WhatsApp.
- **Altas controladas:** solo el dueño da de alta y de baja usuarios (por correo y rol). Al desactivar a alguien se cierran sus sesiones, y no se puede desactivar al último dueño.
- **Sesión sin basura:** `requestCache` está deshabilitado, así que un 401 anónimo no crea filas en `spring_session`. Se mantiene `GET /api/me`: es el patrón estándar y el frontend lo usa para revalidar la sesión después de un F5.
- **Pendiente antes de exponer a internet:** rate limit en `/api/auth/login` (Caddy o `bucket4j`), porque BCrypt es caro y el endpoint es público; backend sin puerto público (`server.address=127.0.0.1` en dev, red interna de Docker en prod); `Cache-Control: no-store` en endpoints autenticados.
- **CORS** limitado al dominio del frontend.
- **Secretos** solo como variables de entorno: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `BOOTSTRAP_OWNER_EMAIL`, `BOOTSTRAP_OWNER_PASSWORD`, `WHATSAPP_APP_SECRET`, `WHATSAPP_VERIFY_TOKEN`, `WHATSAPP_TOKEN`, `WHATSAPP_PHONE_NUMBER_ID`, `LLM_API_KEY`, `SENTRY_DSN`.
- **Logs** sin teléfonos completos ni montos sensibles.
- **Privacidad:** guardar lo mínimo de clientes, aviso en el primer mensaje, proceso para eliminar datos a pedido (Ley 25.326; consultar con un profesional si corresponde registrar la base).
- **Token permanente** de WhatsApp (usuario de sistema) guardado como secreto y rotable.

## 13. Infraestructura, despliegue y operación

**Servicios (Docker Compose en producción):** `postgres`, `api` (una sola JVM, incluye el worker del inbox) y `caddy` (HTTPS automático, sirve el frontend compilado y hace de proxy de `/api` y `/webhooks`).

**Imagen del backend:** build multi-etapa con JDK/JRE 25 (por ejemplo Temurin) o `spring-boot:build-image`. Opcional: `-XX:+UseCompactObjectHeaders`, midiendo el efecto en memoria.

**Sizing:** un VPS de 2 vCPU y 4 GB alcanza con holgura; la JVM necesita más memoria que Node, así que no bajes de 2 GB.

**CI/CD (GitHub Actions)**
1. `backend`: Java 25, Maven con caché, tests con Testcontainers.
2. `frontend`: `npm ci`, lint y build (typecheck incluido en el build).
3. `deploy`: construir la imagen, subirla a un registro y desplegar por SSH (`docker compose pull && up -d`).

**Ventana de despliegue:** fuera del horario de atención del local y nunca en horas pico.

**Operación**
- `pg_dump` nocturno enviado **fuera del VPS** y restauración **probada**.
- Endpoint `/actuator/health`, monitor de uptime y Sentry.
- Alerta si el inbox acumula mensajes pendientes.
- Hardening básico: SSH con clave, firewall (22, 80, 443), actualizaciones de seguridad automáticas.
- **Runbook** corto: qué hacer si cae la API, si se atrasa el inbox o si hay que restaurar un backup.
- **Plan B del negocio:** el teléfono y el papel siguen funcionando siempre.

## 14. Testing

| Nivel | Qué cubre | Herramienta |
|---|---|---|
| Unitario | Calculadoras de precios, costos y equilibrio; máquinas de estado; normalización de teléfonos | JUnit 5 |
| Módulo | Un módulo aislado con sus eventos | `@ApplicationModuleTest` |
| Integración | Repositorios y transacciones con Postgres real | Testcontainers |
| Web | Controllers, permisos y errores | MockMvc |
| Arquitectura | Fronteras entre módulos y capas | `ApplicationModules.verify()` + ArchUnit |
| IA | Conjuntos de mensajes reales y salida esperada | Script de evaluación |
| E2E | Webhook simulado → pedido en el tablero | MockMvc / HTTP |

Prioridad absoluta: **costeo y precios**, **máquinas de estado** y **permisos**.

## 15. Frontend

- **React 19 + TypeScript 5.9 + Vite 8 + Tailwind 4**, instalable como PWA y pensado para tablet (botones grandes, alerta sonora con botón "Activar sonido", pantalla siempre encendida con Wake Lock).
- **Tipos generados desde OpenAPI** con `openapi-typescript`. El resultado (`src/api/schema.d.ts`) se commitea porque el CI no levanta el backend; se regenera con `npm run api:types`. Un cambio de contrato en Java rompe la compilación del frontend, no a un usuario. TypeScript queda fijado en 5.9 hasta que el generador soporte TS 7.
- **Router desde R1 (React Router).** `App.tsx` resuelve la sesión (`useSesion`, máquina de estados `cargando | anonimo | autenticado | error`); con sesión, `AppRoutes` monta las rutas dentro de `AppLayout`. `SoloDuenio` oculta pantallas de dueño: es UX, la autorización real es del backend. En producción Caddy tiene que devolver `index.html` para cualquier ruta del SPA.
- **TanStack Query desde R1** para el estado del servidor: un `queries.ts` por feature con *query keys* e invalidación después de cada mutación. El estado de los formularios queda en `useState`. Los listados paginados incluyen filtros y página en la *query key* y usan `placeholderData: keepPreviousData` para que la tabla no se vacíe al cambiar de página; la búsqueda por texto espera ~300 ms antes de pedir.
- **Un único punto de `fetch`:** `src/api/client.ts` maneja CSRF, cookies, `ProblemDetail` y respuestas 204.
- **Regla de UI:** las pantallas usan `shared/ui` y tokens de `index.css`; no escriben colores sueltos.
- **SSE:** al reconectar, refetch del estado; SSE no es la fuente de verdad.
- **Pantalla de carga rápida** como prioridad de UX: la métrica es cargar un pedido mientras el cliente aún habla por teléfono.
- Moneda con `Intl.NumberFormat('es-AR', { style: 'currency', currency: 'ARS', maximumFractionDigits: 0 })`, en un único lugar.
- Organización **por feature**, no por tipo de archivo.

## 16. Convenciones

- Dominio en español (`pedido`, `insumo`, `jornada`); términos técnicos en inglés.
- Records para DTOs, eventos y value objects; Lombok solo en entidades (sin `@Data` en entidades JPA).
- Entidades con `LAZY` explícito en `@ManyToOne` y `@Version` donde haya concurrencia.
- Una clase `Auditable` con `@MappedSuperclass` para `creado_en` y `actualizado_en`.
- Variables de entorno en `MAYUSCULAS_CON_GUION_BAJO`, validadas al iniciar.
- Un `Clock` inyectable en vez de `Instant.now()`.
- Sin funciones en preview de Java.

## 17. Registro de decisiones (ADR resumido)

| # | Decisión | Alternativas | Motivo | Revisar cuando |
|---|---|---|---|---|
| 1 | Monolito modular con Spring Modulith | Microservicios | Un solo mantenedor; fronteras verificables | Equipo o carga muy superiores |
| 2 | Java 25 + Spring Boot 4.1 | NestJS | Mayor productividad con el ecosistema Java/Spring; Modulith aporta módulos verificables | — |
| 3 | Sin Redis; inbox y eventos en Postgres | Redis + BullMQ | Una pieza menos para operar | Volumen muy alto |
| 4 | Login local con email + contraseña (BCrypt 12) y sesión JDBC en Postgres | Google OIDC, JWT | No depende de un proveedor externo ni de una cuenta de Google; el panel funciona aunque no haya internet (solo LAN); revocación de sesión inmediata al borrar la fila | Necesidad de MFA, recuperación de contraseña self-service o login para terceros |
| 5 | SSE para el tablero | WebSocket/STOMP | Solo hay empuje del servidor al cliente | Necesidad de canal bidireccional |
| 6 | Dinero en `long` + costos unitarios en `numeric` | Todo en `decimal` | Exactitud con precisión suficiente en insumos baratos | — |
| 7 | WhatsApp Cloud API oficial | Librerías no oficiales | Riesgo de bloqueo | — |
| 8 | Dos intérpretes separados (clientes y dueño) | Un solo asistente | Menor superficie de ataque | — |
| 9 | LLM detrás de un puerto y solo devuelve JSON | Respuestas libres del modelo | Seguridad y costos | Modelos mejores o más baratos |
| 10 | Delivery propio fuera; PedidosYa por resumen diario | Integración con la API de partners | Integración requiere ser partner y es un proyecto en sí | Peso de PedidosYa en las ventas |
| 11 | Monorepo | Repos separados | Un solo mantenedor, contrato front/back sincronizado | Varios clientes con configuración propia |
| 12 | VPS siempre encendido | Planes gratuitos que duermen | Un webhook perdido es un pedido perdido | — |
| 13 | Persistencia sin puertos: los servicios usan los repositorios de Spring Data y la entidad JPA es también el objeto de dominio (sin `CompraEntity` ni mappers) | Puertos y adaptadores para la base (nivel 1); dominio y entidad separados con mappers (nivel 2) | Spring Data ya es una interfaz; los tests con Testcontainers prueban lo que importa (locks, secuencias, migraciones) y un *fake* en memoria no; Modulith ya impide que otro módulo toque los repositorios; un solo mantenedor. Es un atajo elegido, no hexagonal estricto. Los **servicios externos** (WhatsApp, LLM, pagos) sí van siempre detrás de un puerto | Una segunda fuente de datos, un dominio cuya lógica empiece a depender de la persistencia, o tests de servicio que necesiten correr sin base |

## 18. Supuestos y pendientes

- [ ] Versiones definitivas: Spring Modulith compatible con Boot 4.1, Flyway con PostgreSQL 18, Lombok (≥ 1.18.42) y ByteBuddy/Mockito compatibles con JDK 25.
- [ ] Nombre de los starters de Boot 4.1 (sesión JDBC, actuator, seguridad).
- [x] Reglas de precio (docena surtida, lomo, combos, redondeo): resueltas en el catálogo (2026-11-19). Tarifas con solo precio por unidad, todo es una surtida, descuentos solo como combos, centavos enteros sin redondeo (ver 8.2).
- [ ] Si el portal de PedidosYa permite exportar el reporte de ventas.
- [ ] Qué cubre exactamente el flujo del dueño en R2 (compras y gastos primero; consultas después).
- [ ] Hosting y dominio definitivos.
- [ ] Rate limit en `/api/auth/login` y `Cache-Control: no-store` antes de exponer el backend a internet.
- [ ] Modelo de cuentas para dispositivos compartidos (una cuenta por persona o por dispositivo).
