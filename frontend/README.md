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
- **No hay router todavía.** Con login y una sola pantalla alcanza un render
  condicional. Entra cuando existan pedidos, catálogo y finanzas.

