# Frontend — Empanadas Ops

React 19 + TypeScript + Vite 8 + Tailwind 4.

## Comandos

```bash
npm install          # instalar dependencias (una vez)
npm run dev          # servidor de desarrollo en http://localhost:5173
npm run build        # typecheck + build de producción en dist/
npm run preview      # servir dist/ localmente
npm run lint         # oxlint
npm run typecheck    # solo TypeScript
npm run api:types    # regenerar tipos desde el backend (requiere :8080 arriba)
npm run sin-conexion # chequeo sin conexión con Playwright (requiere npm run preview arriba)
node scripts/tablero-en-vivo.mjs  # tablero en vivo (SSE) con Playwright, sobre dist/ (requiere npm run build)
node scripts/alertas-sonido.mjs   # avisos sonoros con Playwright, sobre dist/ (requiere npm run build)
node scripts/usuarios.mjs         # Mi cuenta y Configuración › Usuarios con Playwright, sobre dist/ (requiere npm run build)
```

## Cómo se conecta con el backend

En desarrollo, Vite hace de proxy: todo `/api/**` se reenvía a
`http://localhost:8080`. Para el navegador es el mismo origen, así que la cookie
`SESSION` y el CSRF funcionan sin CORS.

En producción, ese mismo trabajo lo hace Caddy: sirve `dist/` y proxya `/api`.

## Estructura

```
src/
├── api/          cliente HTTP (client.ts) y tipos generados (schema.d.ts)
├── app/          punto de entrada de la UI y, más adelante, rutas
├── features/     una carpeta por funcionalidad (auth, inicio, pedidos...)
├── shared/       componentes reutilizables (ui/) y utilidades (lib/)
├── index.css     tokens de diseño (colores, radios, sombras)
└── main.tsx      monta React en el DOM
```

Regla: las pantallas usan componentes de `shared/ui` y tokens; no escriben
colores sueltos. Así un rediseño se hace en `index.css` y `shared/ui`.

## Notas

- **`src/api/schema.d.ts` se commitea.** El CI no puede levantar el backend para
  regenerarlo. Se actualiza a mano con `npm run api:types` cuando cambia la API.
- **Los tipos generados son estrictos gracias al backend.** Los records de los
  DTOs (`MeResponse`, `CsrfResponse`) anotan cada campo con `@NotNull`, y
  springdoc lo traduce a `required` en el OpenAPI. Si un campo aparece con `?` en
  `schema.d.ts`, es que le falta esa anotación al record de Java, no que el campo
  sea realmente opcional.
- **TypeScript está fijado en 5.9**, no en 7. `openapi-typescript` 7 usa la API
  del compilador de TypeScript, que la versión 7 (nativa) ya no expone igual
  (`ts.factory` / `ts.SyntaxKind` quedan `undefined`). Revisar cuando
  `openapi-typescript` publique soporte para TS 7.
- **Los campos opcionales llegan como `null`, no como `undefined`.** El tipo
  generado dice `costoUnitario?: number`, pero Jackson manda `null`. Compará con
  `== null` (cubre los dos casos), nunca con `=== undefined`.
- **Router (React Router) y TanStack Query desde R1.** `App.tsx` decide entre
  carga, error, login o la app; con sesión, `AppRoutes` arma las rutas dentro de
  `AppLayout`. `SoloDuenio` oculta pantallas al empleado, pero es UX: la
  seguridad real es el 403 del backend.
- **Estado del servidor = TanStack Query; estado del formulario = `useState`.**
  Cada feature tiene su `queries.ts` con las *query keys* y los hooks. Después
  de una mutación se invalidan las keys afectadas (registrar una compra
  invalida compras **e** insumos, porque el backend recalcula el costo).
- **Fechas de negocio (`"2026-11-02"`) no se convierten a `Date`.** `new Date`
  las interpreta como medianoche UTC, que en Argentina todavía es el día
  anterior. Usar `shared/lib/fechas.ts`.
- **Plata:** la API habla en centavos; `shared/lib/dinero.ts` formatea y
  parsea pesos en formato argentino (`10.000`, `10000,50`).
- **Sin `crypto.randomUUID()`:** solo existe en HTTPS o localhost, y la tablet
  abre la app por HTTP en la LAN.


## Sin conexión (S4, S6)

- **Lo cargado se guarda en `localStorage`** (`empanadas-ops:consultas`, con
  `@tanstack/react-query-persist-client` y `@tanstack/query-async-storage-persister`,
  versiones fijas): dura 24 h y se descarta cuando cambia la versión de
  `package.json` (buster). Si cambia la forma de una respuesta, subí la versión.
  No se guardan la cola de impresión (reimprimiría), los datos de la toma ni la
  cotización. Salir o un 401 de `/api/me` borran todo lo guardado.
- **Sin conexión** las consultas quedan en pausa con sus datos (sin pantallas de
  error), arriba aparece "Sin conexión, datos de HH:MM" y `apiFetch` rechaza todo
  pedido con un mensaje claro (`src/api/conexion.ts`): no se envía nada. Al volver,
  la pastilla se va y se vuelve a pedir. Abrir la app sin conexión usa el último
  usuario guardado y se confirma con el servidor apenas vuelve.
- **Service worker** (`sw/sw.js`, lo arma un plugin en `vite.config.ts` solo en
  `vite build`): guarda `index.html` y los archivos del build para abrir la app
  sin conexión; nunca toca `/api`. Las páginas van primero a la red, y una versión
  nueva toma el control al instante. No es instalable: no hay manifest. En
  `npm run dev` no se registra.

## Tablero en vivo y sonido (S2, S3)

- **Una sola suscripción** (`features/pedidos/enVivo/tableroEnVivo.ts`, montada en
  `App.tsx` con sesión): `EventSource` a `/api/pedidos/eventos` (mismo origen, con
  la cookie). Cada evento invalida todo `pedidos` (cola de impresión incluida),
  agrupando ráfagas en una sola recarga; al (re)conectar vuelve a pedir una vez,
  porque SSE no es la fuente de verdad. Sin conexión o al salir se cierra; al
  volver se abre. Si el navegador deja de reintentar (401, 503), reintenta con
  espera creciente hasta 60 s.
- **Polling de respaldo:** con el stream arriba, el tablero y la cola de impresión
  bajan a 30 s (`useRefrescoPedidos`); caído más de 6 s, vuelven a 10 s y 5 s.
- **`X-Origen`:** cada cambio a `/api/pedidos` lleva el id de la pestaña
  (`src/api/origen.ts`, en `sessionStorage`); el evento lo devuelve y así un pedido
  tomado acá no suena acá.
- **Sonido** (`features/pedidos/alertas/`, con Web Audio, sin archivos): pedido
  nuevo de otra pestaña o equipo, y retiro cerca (N minutos antes de `retiraA`,
  15 por defecto, pedido Pendiente o En preparación, una vez por pedido y día en
  este equipo). Nunca suena por datos restaurados sin conexión. El silencio y los
  minutos (Configuración › Pedidos, 5–60) se guardan en `localStorage` de este
  equipo. Hasta el primer toque el navegador bloquea el audio: arriba aparece
  "Activar sonido". Cada sonido emite `empanadas:sonido` en `window` (lo usan los
  chequeos). `avisarPedidoPorConfirmar` queda listo para los pedidos del bot (R3).
