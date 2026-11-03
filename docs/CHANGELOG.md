# Changelog

Registro de cada feature o cambio relevante: qué decisiones se tomaron, por qué y qué se implementó.
Las entradas más nuevas van arriba.

---

## 2026-11-03 — R1: insumos y compras (backend)

Primera pieza del costeo: saber cuánto cuesta hoy cada insumo, para después calcular el costo de cada empanada.

### Decisiones

- **Orden de R1: costeo primero.** Insumos y compras → recetas → catálogo; pedidos y comanda después. Trade-off aceptado: el costeo da visibilidad, pero no le saca el papel al local.
- **La compra es un hecho; el costo por unidad es un dato derivado.** Se guarda lo que pasó ("1 kg de queso por $10.000") y se deriva el costo por gramo. Las compras no se editan ni se borran: se anulan.
- **Compra = cabecera + detalle.** Un ticket del mayorista trae varios insumos: se anula entero y conserva proveedor y fecha.
- **`fecha` ≠ `creado_en`.** Cuándo se compró no es cuándo se cargó. El último precio se decide por `fecha`, así un ticket viejo cargado tarde no pisa el costo de una compra más nueva.
- **Costo de reposición (último precio), no el más alto ni FIFO ni promedio.** FIFO y el promedio ponderado necesitan saber el stock exacto, que no es confiable (merma, errores de carga). "El más alto" se queda pegado ante una oferta o una compra de emergencia cara.
- **Sin stock en esta etapa.** "Egresos" de insumos y stock quedan para R4; la disponibilidad para vender se resolverá en operación (producidas por jornada − vendidas + botón agotado), pendiente de confirmar cómo produce la cocina.
- **Compras y gastos son tablas distintas.** Se unifica por comportamiento, no por apariencia: una compra de insumo cambia costos de recetas, la luz no. La vista de "toda la plata que sale" se arma en `finanzas` leyendo ambas. Los costos fijos son configuración, no filas generadas automáticamente.
- **El costo guardado en el insumo es una caché (desnormalización).** No por rendimiento (con estos volúmenes no importa), sino por fronteras entre módulos (`recetas` no tiene que conocer cómo funcionan las compras) y porque detectar "el costo cambió" necesita un valor anterior. Riesgo: desincronización; se mitiga con un único escritor, una función pura que lo reconstruye y tests.
- **Pensado para el chatbot del dueño (R2) sin construirlo.** Conversión de unidades y validaciones en el dominio, un único caso de uso para todos los canales y el campo `origen` (`MANUAL` / `ASISTENTE`). Alias de insumos y "100 lucas" quedan para el intérprete de R2.
- **Solo el dueño** ve y carga insumos y compras (los costos revelan el margen). Se puede abrir a empleados cambiando una regla.

### Implementado

- Migración `V5__abastecimiento.sql`: `insumo` (nombre único sin distinguir mayúsculas, `costo_unitario numeric(18,6)`, `version`), `compra` y `compra_item`, con `CHECK` como red de seguridad.
- Módulo `abastecimiento` (Modulith, depende solo de `shared` y `usuarios`):
  - Dominio: `UnidadCompra` (kg→g, l→ml, rechaza unidades incompatibles), `CostoVigente` (función pura, escala 6, `HALF_EVEN`), `Compra.agregarItem` con las validaciones, `Insumo.actualizarCosto`.
  - Aplicación: `AbastecimientoService` registra y anula compras y recalcula el costo con `SELECT … FOR UPDATE` sobre los insumos afectados.
  - API (`DUENIO`): `GET/POST /api/insumos`, `GET/POST /api/compras`, `POST /api/compras/{id}/anular`.
- `shared`: `DatoInvalidoException` (400), `NoEncontradoException` (404), `ConflictoException` (409) y `ClockConfig.ZONA_NEGOCIO`.
- Tests: dominio puro (conversión y costo, con los ejemplos reales: 1 kg de queso a $10.000 → $10/g; 15 tapas a $15.000 → $1.000/u) y 23 tests HTTP (permisos, ticket viejo, anulación, validaciones sin efectos).
- Pendiente: pantallas del frontend (próximo paso, clase por clase).

---

## 2026-11-02 — Limpieza posterior a R0

### Decisiones

- **El código manda sobre los documentos de planificación.** Los documentos previos al desarrollo (login con Google, módulo `Dinero`, etc.) quedaron desactualizados; `docs/arquitectura.md` y el `README.md` se alinean con lo que existe hoy y marcan como *(previsto)* o *pendiente* lo que todavía no está.
- **Un archivo de cookies no se versiona.** `backend/cookies.txt` (cookie `SESSION` generada con curl en pruebas manuales) se sacó del índice de Git y se ignora. Era una sesión de desarrollo contra `localhost`, así que no hace falta reescribir el historial, pero el patrón es peligroso: el mismo comando contra producción filtraría una sesión válida.
- **No se cambia código por una sospecha.** Se sospechaba que `@ExceptionHandler(Exception.class)` en `ApiExceptionHandler` convertía en 500 las excepciones propias de Spring MVC (`ResponseStatusException`, validación, JSON mal formado, método no permitido). Un test demostró que no: Spring Boot registra su `ProblemDetailsExceptionHandler` con `@Order(0)`, así que se consulta antes que nuestro `@RestControllerAdvice` (que tiene la prioridad más baja por defecto) y resuelve esas excepciones con su status correcto. El handler propio solo atrapa lo realmente inesperado. El test queda como protección por si alguien cambia ese orden.
- **Sin dependencias ni clases muertas.** Se quitó `spring-boot-starter-security-oauth2-client` (y su starter de test), que había quedado de cuando el login era con Google, y la interfaz `UsuarioService` vacía junto con su implementación. Menos superficie, menos configuración automática que nadie usa.

### Implementado

- `ErrorHandlingTest` + `testsupport/ErrorTestController`: fija que `ResponseStatusException` → su status (409), body inválido → 400, JSON mal formado → 400, método incorrecto → 405 y excepción inesperada → 500 genérico sin filtrar detalles internos. El controller de prueba vive fuera del paquete base para que el *component scan* no lo levante en otros tests.
- `.gitignore`: ignora `cookies.txt` y `*.cookies`.
- `pom.xml`: sin los starters de OAuth2.
- `docs/arquitectura.md`: rol `DUENIO` (como en el código), claves `bigint` identity (como en las migraciones), qué tablas existen hoy, roles por ruta en `SecurityConfig`, y archivos/herramientas previstos marcados como tales (despliegue de producción, MapStruct, ArchUnit explícito, Sentry, hilos virtuales).
- `README.md`: estructura de `deploy/` y fila de tests alineadas con el estado real.
