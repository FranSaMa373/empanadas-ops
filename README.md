# 🥟 Empanadas Ops

Sistema de pedidos y gestión para pequeños negocios gastronómicos: recibe pedidos por WhatsApp, los muestra en un tablero en tiempo real y calcula el costo real de cada receta.

![CI](https://github.com/FranSaMa373/empanadas-opt/actions/workflows/ci.yml/badge.svg)

> **Estado:** primer release alpha, `0.1.0-alpha.1`, en prueba; en desarrollo activo (ver el [roadmap](#roadmap)).
> **Datos:** este repositorio no contiene datos reales de ningún negocio. Menú, precios y costos de ejemplo son ficticios.

---

## ¿Qué problema resuelve?

Muchos locales gastronómicos toman pedidos por teléfono y los anotan en papel. Eso genera llamadas perdidas, errores al anotar y poca visibilidad sobre ventas y costos, y más todavía en un contexto con inflación, donde el costo de los insumos cambia seguido.

Este proyecto suma un canal de WhatsApp y una capa de gestión **sin reemplazar lo que ya funciona**. Se desarrolla junto a un negocio real, de ahí sus decisiones pragmáticas: plan B manual siempre vigente, revisión humana de lo que interpreta la IA y costos operativos acotados.

## Funcionalidades

**Operación**
- Toma de pedidos en el mostrador (teléfono y mostrador) con una pantalla igual a la comanda de papel: Horno y Frita por gusto, hora de retiro cada 5 minutos o Mostrador, número del día y el combo más barato del día aplicado solo (cada combo puede limitarse a algunos días de la semana).
- Comanda impresa de 80 mm (copia local y de cocina) desde el navegador, con cola de impresión que imprime sola; al imprimirse, las empanadas salen del stock.
- Pantalla Comandas con los pedidos de la noche: estados (Tomado, En preparación, Para retirar, Retirado, Cancelado) y cobro aparte (Mercado Pago o efectivo).
- Horario de la semana en Configuración > Negocio: cada día con cero o más horarios (por ejemplo martes de 12 a 14 y de 19 a 22); los horarios de retiro de Tomar pedido salen de los de hoy, y los días que abre se calculan solos.
- Finanzas (solo el dueño), con dos pestañas: Cierre de caja por día (esperado por medio de pago, lo contado y la diferencia) y Equilibrio.
- Tablero en tiempo real para la cocina, con alerta sonora, pensado para tablet (pendiente).
- Cobro anticipado por Mercado Pago (pendiente).
- Canales externos (por ejemplo, plataformas de delivery) registrados con comisión configurable y resumen diario.

**Gestión**
- Insumos con unidades y conversiones, compras y gastos.
- Recetas con merma y rendimiento: costo por empanada y por docena.
- Catálogo con precios: tarifas (Común por defecto) con precio por unidad, combos del dueño, margen de contribución por empanada y por combo, y cotizador.
- Stock de insumos y empanadas como libro de movimientos: las compras suman solas, egresos, ajustes por conteo y consumo de la receta al cargar empanadas.
- Costos fijos con su frecuencia (semanal a anual) e historial de montos, totales por semana y por mes, y punto de equilibrio en docenas por día y por semana (rango del gusto que más deja al que menos, con los días que abre según el horario de la semana).
- Margen por canal.
- Alerta cuando la suba de un insumo reduce el margen de un producto.

**WhatsApp**
- **Asistente para el dueño:** carga compras y gastos por mensaje, con confirmación y "deshacer".
- **Bot de clientes:** interpreta pedidos en lenguaje natural, pide confirmación y deja el pedido para revisión humana.

## Cómo funciona

```
Cliente (WhatsApp) ─► Webhook ─► Inbox (PostgreSQL) ─► Worker
                                                        │ máquina de estados
                                                        │ intérprete (LLM) → JSON validado
                                                        ▼
                                          Pedido ─► evento de dominio ─► Tablero (SSE)

Dueño (WhatsApp) ──► Asistente ─► acción propuesta ─► confirmación ─► compra / gasto
                                                                          │
                                           costo de insumo → costo de receta → alerta de margen
```

## Stack

| Capa | Tecnología |
|---|---|
| Backend | Java 25, Spring Boot 4.1, Spring Modulith, Spring Security (login local), Spring Data JPA |
| Base de datos | PostgreSQL 18, Flyway |
| Frontend | React 19, TypeScript 5.9, Vite 8, Tailwind CSS 4, React Router, TanStack Query |
| Contrato de API | OpenAPI (springdoc) con tipos TypeScript generados (`openapi-typescript`) |
| Tests | JUnit 5, Mockito, MockMvc, Testcontainers, Spring Modulith (verificación de módulos) |
| Infraestructura | Docker Compose, Caddy, GitHub Actions |
| IA | LLM detrás de un puerto (intercambiable) |

## Decisiones de diseño destacadas

- **Monolito modular verificable:** módulos con fronteras comprobadas por Spring Modulith y ArchUnit. Escalar significa extender, no multiplicar servidores.
- **Eventos sin broker:** outbox transaccional para eventos de dominio e *inbox* en PostgreSQL para los mensajes de WhatsApp. Una pieza menos para operar.
- **Puertos y adaptadores:** WhatsApp, el LLM y los pagos van detrás de interfaces.
- **Dinero exacto:** montos en centavos (`long`) y costos unitarios de insumos en `numeric(18,6)`, redondeando una sola vez al final.
- **Historial confiable:** el stock es un libro de movimientos *append-only* y el precio, los combos y el total se congelan en cada pedido. El historial de estados del pedido y las acciones del asistente van a seguir la misma regla (previstos).
- **Dominio puro:** las calculadoras de precios, costos y equilibrio son funciones sin dependencias de framework, cubiertas por tests.
- **Contrato sincronizado:** los tipos TypeScript se generan desde OpenAPI, así un cambio en el backend rompe la compilación del frontend y no a un usuario. El archivo generado se commitea porque el CI no levanta el backend.

## Seguridad

- Webhooks con **verificación de firma** (HMAC) e **idempotencia** por ID de mensaje.
- **IA acotada:** el modelo solo devuelve JSON validado contra un esquema; las respuestas a los usuarios salen de plantillas del código, nunca del modelo. Esto evita que el bot se use como un chat de IA abierto y reduce el riesgo de *prompt injection*.
- **Dos intérpretes separados:** el de clientes no tiene acceso a compras, costos ni configuración; el del dueño solo responde a números autorizados y exige confirmación.
- Límites de mensajes y de gasto de tokens por usuario.
- Login local con **email y contraseña** (BCrypt 12) y sesión en PostgreSQL vía Spring Session; cookie `httpOnly`, `SameSite=Lax`, CSRF habilitado y roles por endpoint. Sin OAuth ni JWT.
- **Sesión sin basura:** un 401 anónimo no crea filas en `spring_session`.
- **Login con límite:** 5 intentos fallidos por IP cada 15 minutos; después responde 429 con `Retry-After`. Las respuestas de `/api` llevan `Cache-Control: no-store`.
- **Perfil `prod`** (`SPRING_PROFILES_ACTIVE=prod`): cookie `Secure`, Swagger y OpenAPI apagados, actuator solo con `/actuator/health` (sin detalles) y la IP del cliente tomada del `X-Forwarded-For` del reverse proxy.
- Secretos solo como variables de entorno; nunca versionados.

## Estructura del repositorio

```
.
├─ backend/     # Java 25 · Spring Boot 4.1 · Maven
├─ frontend/    # React + TypeScript + Vite
├─ deploy/      # Docker Compose de desarrollo y de producción (Caddy, backups)
├─ docs/        # arquitectura y decisiones
└─ .github/     # workflows de CI/CD
```

## Ejecutar en local

**Requisitos:** JDK 25, Node.js (LTS) y Docker.

```bash
# 1. Base de datos
docker compose -f deploy/docker-compose.yml up -d

# 2. Variables de entorno (en tu shell o en la configuración de tu IDE)
export DB_URL=jdbc:postgresql://localhost:5432/empanadas
export DB_USERNAME=empanadas
export DB_PASSWORD=empanadas
# Solo hacen falta la primera vez, para crear el dueño inicial.
export BOOTSTRAP_OWNER_EMAIL=duenio@test.com
export BOOTSTRAP_OWNER_PASSWORD=<una-contraseña-larga>

# 3. Backend
cd backend
./mvnw spring-boot:run

# 4. Frontend (en otra terminal)
cd frontend
npm install
npm run dev
```

> Los valores de ejemplo son solo para desarrollo local. El backend escucha en
> `:8080` y el frontend en `:5173`; Vite proxya `/api` al backend, así que para
> el navegador es un solo origen y las cookies funcionan sin CORS.

### Variables de entorno

| Variable | Requerida | Uso |
|---|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Sí | Conexión a PostgreSQL |
| `BOOTSTRAP_OWNER_EMAIL`, `BOOTSTRAP_OWNER_PASSWORD` | Solo el primer arranque | Crean el primer usuario dueño si la tabla `usuario` está vacía |
| `WHATSAPP_APP_SECRET`, `WHATSAPP_VERIFY_TOKEN`, `WHATSAPP_TOKEN`, `WHATSAPP_PHONE_NUMBER_ID` | Solo para WhatsApp | Webhook y envío de mensajes |
| `LLM_API_KEY` | Solo para el intérprete | Proveedor del modelo |
| `SENTRY_DSN` | Opcional | Reporte de errores |

### Primer usuario

No hay registro público. El primer dueño se crea con
`BOOTSTRAP_OWNER_EMAIL` y `BOOTSTRAP_OWNER_PASSWORD` **solo si la tabla
`usuario` está vacía**; después esas variables no hacen nada y conviene
quitarlas del entorno. La contraseña se guarda como hash BCrypt (coste 12).
El resto de los usuarios los da de alta el dueño desde el panel (R1).

### PC del mostrador: impresión de la comanda

La comanda se imprime desde el navegador en una impresora térmica de 80 mm:

1. Instalá la impresora térmica como **impresora predeterminada** del sistema, con papel de **80 mm** y en **modo gráfico** (no solo texto): el redondel de las empanadas al horno es un dibujo. Si corta el papel sola, corta entre la copia local y la de cocina.
2. Abrí Chrome con impresión de quiosco, así `window.print()` va directo a la impresora sin diálogo:

   ```bash
   google-chrome --kiosk --kiosk-printing http://<servidor>/pedidos/nuevo
   ```

   (`--kiosk` es opcional: pantalla completa. Sin `--kiosk-printing`, cada comanda abre el diálogo de impresión y hay que confirmarlo.)
3. Mientras **Tomar pedido** o **Comandas** están abiertas, los pedidos pendientes de imprimir salen solos cada ~5 s.

> Dejá la cola abierta en **una sola PC**: el backend todavía no reparte los pedidos en cola, así que dos PC imprimirían la misma comanda. Sin `--kiosk-printing`, cancelar el diálogo igual marca el pedido como impreso; se reimprime desde Comandas.

### Producción

La [guía de deploy](docs/deploy.md) tiene dos caminos:

- **Deploy gratis para la etapa de prueba:** frontend en Vercel, backend en Render (Docker, plan free) y Postgres en Neon (`render.yaml`, `frontend/vercel.json`). Costo cero; el backend se duerme a los 15 minutos sin uso y tarda unos minutos en despertar.
- **VPS** con Docker Compose y Caddy (HTTPS automático, perfil `prod`, backups diarios de Postgres), con la migración de los datos desde Neon.

### Tipos de la API

`frontend/src/api/schema.d.ts` se genera desde `/v3/api-docs` y se commitea:

```bash
cd frontend
npm run api:types   # requiere el backend levantado en :8080
```

## Tests

```bash
cd backend && ./mvnw verify                  # requiere Docker (Testcontainers)
cd frontend && npm run lint && npm run build # lint + typecheck + build
```

## Roadmap

- [ ] **R0 — Fundaciones:** repo, CI, base migrada, autenticación y esqueleto del frontend
- [ ] **R1 — Operación y costeo:** catálogo, insumos, recetas, costos fijos, pedidos con carga manual, comanda impresa, cobro manual y cierre de caja (hechos); falta el tablero en tiempo real
- [ ] **R2 — Asistente del dueño:** compras y gastos por WhatsApp y alerta de margen
- [ ] **R3 — Bot de clientes:** pedidos por WhatsApp con revisión humana, retiro programado y cobro anticipado
- [ ] **R4 — Gestión completa:** cantidad previsible y disponibilidad para la venta a partir del stock, dashboard y canales externos (el stock de insumos y empanadas con conteo ya está hecho, como libro de movimientos)

## Documentación

- [Arquitectura y estructura](docs/arquitectura.md)
- [Changelog: decisiones e implementación por feature](docs/CHANGELOG.md)
- [Deploy: gratis (Vercel + Render + Neon) y en un VPS](docs/deploy.md)

## Licencia y autor

Todos los derechos reservados hasta definir una licencia.

Desarrollado por **Francisco San Martín** · [GitHub](https://github.com/FranSaMa373)
