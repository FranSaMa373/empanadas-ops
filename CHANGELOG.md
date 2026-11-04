# Changelog

Registro de cada feature o cambio relevante: qué decisiones se tomaron, por qué y qué se implementó.
Las entradas más nuevas van arriba.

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
