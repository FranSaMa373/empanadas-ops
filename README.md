# 🥟 Empanadas Ops

Sistema de pedidos y gestión para pequeños negocios gastronómicos: recibe pedidos por WhatsApp, los muestra en un tablero en tiempo real y calcula el costo real de cada receta.

![CI backend](https://github.com/<usuario>/<repo>/actions/workflows/ci-backend.yml/badge.svg)
![CI frontend](https://github.com/<usuario>/<repo>/actions/workflows/ci-frontend.yml/badge.svg)

> **Estado:** en desarrollo activo (ver el [roadmap](#roadmap)).
> **Datos:** este repositorio no contiene datos reales de ningún negocio. Menú, precios y costos de ejemplo son ficticios.

---

## ¿Qué problema resuelve?

Muchos locales gastronómicos toman pedidos por teléfono y los anotan en papel. Eso genera llamadas perdidas, errores al anotar y poca visibilidad sobre ventas y costos, y más todavía en un contexto con inflación, donde el costo de los insumos cambia seguido.

Este proyecto suma un canal de WhatsApp y una capa de gestión **sin reemplazar lo que ya funciona**. Se desarrolla junto a un negocio real, de ahí sus decisiones pragmáticas: plan B manual siempre vigente, revisión humana de lo que interpreta la IA y costos operativos acotados.

## Funcionalidades

**Operación**
- Carga manual de pedidos (teléfono y mostrador) con estados, historial y retiro programado.
- Tablero en tiempo real para la cocina, con alerta sonora, pensado para tablet.
- Pagos manuales y cobro anticipado.
- Canales externos (por ejemplo, plataformas de delivery) registrados con comisión configurable y resumen diario.

**Gestión**
- Insumos con unidades y conversiones, compras y gastos.
- Recetas con merma y rendimiento: costo por empanada y por docena.
- Costos fijos, punto de equilibrio y margen por canal.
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
| Backend | Java 25, Spring Boot 4.1, Spring Modulith, Spring Security (login con Google), Spring Data JPA |
| Base de datos | PostgreSQL 18, Flyway |
| Frontend | React, TypeScript, Vite, Tailwind CSS, TanStack Query (PWA) |
| Contrato de API | OpenAPI (springdoc) con cliente TypeScript generado |
| Tests | JUnit 5, Mockito, Testcontainers, ArchUnit |
| Infraestructura | Docker Compose, Caddy, GitHub Actions |
| IA | LLM detrás de un puerto (intercambiable) |

## Decisiones de diseño destacadas

- **Monolito modular verificable:** módulos con fronteras comprobadas por Spring Modulith y ArchUnit. Escalar significa extender, no multiplicar servidores.
- **Eventos sin broker:** outbox transaccional para eventos de dominio e *inbox* en PostgreSQL para los mensajes de WhatsApp. Una pieza menos para operar.
- **Puertos y adaptadores:** WhatsApp, el LLM y los pagos van detrás de interfaces.
- **Dinero exacto:** montos en centavos (`long`) y costos unitarios de insumos en `numeric(18,6)`, redondeando una sola vez al final.
- **Historial confiable:** estados de pedido y acciones del asistente se registran en tablas *append-only*; el precio y el costo se congelan en cada ítem del pedido.
- **Dominio puro:** las calculadoras de precios, costos y equilibrio son funciones sin dependencias de framework, cubiertas por tests.
- **Contrato sincronizado:** el cliente TypeScript se genera desde OpenAPI, así un cambio en el backend rompe la compilación del frontend y no a un usuario.

## Seguridad

- Webhooks con **verificación de firma** (HMAC) e **idempotencia** por ID de mensaje.
- **IA acotada:** el modelo solo devuelve JSON validado contra un esquema; las respuestas a los usuarios salen de plantillas del código, nunca del modelo. Esto evita que el bot se use como un chat de IA abierto y reduce el riesgo de *prompt injection*.
- **Dos intérpretes separados:** el de clientes no tiene acceso a compras, costos ni configuración; el del dueño solo responde a números autorizados y exige confirmación.
- Límites de mensajes y de gasto de tokens por usuario.
- Login con **Google (OpenID Connect)** y autorización por una lista propia de usuarios; sesión con cookie `httpOnly`, CSRF habilitado y roles por endpoint. No se almacenan contraseñas.
- Secretos solo como variables de entorno; nunca versionados.

## Estructura del repositorio

```
.
├─ backend/     # Java 25 · Spring Boot 4.1 · Maven
├─ frontend/    # React + TypeScript + Vite
├─ deploy/      # Docker Compose, Caddyfile, scripts de backup y despliegue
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
export GOOGLE_CLIENT_ID=<tu-client-id>
export GOOGLE_CLIENT_SECRET=<tu-client-secret>
export BOOTSTRAP_OWNER_EMAIL=<tu-correo-de-google>

# 3. Backend
cd backend
./mvnw spring-boot:run

# 4. Frontend (en otra terminal)
cd frontend
npm install
npm run dev
```

> Los valores de ejemplo son solo para desarrollo local. Copiá `.env.example` para ver todas las variables.

### Variables de entorno

| Variable | Requerida | Uso |
|---|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Sí | Conexión a PostgreSQL |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | Sí | Login con Google |
| `BOOTSTRAP_OWNER_EMAIL` | Sí (primer arranque) | Correo del primer usuario con rol dueño |
| `WHATSAPP_APP_SECRET`, `WHATSAPP_VERIFY_TOKEN`, `WHATSAPP_TOKEN`, `WHATSAPP_PHONE_NUMBER_ID` | Solo para WhatsApp | Webhook y envío de mensajes |
| `LLM_API_KEY` | Solo para el intérprete | Proveedor del modelo |
| `SENTRY_DSN` | Opcional | Reporte de errores |

### Login con Google

1. Creá un proyecto en Google Cloud y unas credenciales OAuth de tipo *aplicación web*.
2. Autorizá la URI de redirección `http://localhost:8080/login/oauth2/code/google`.
3. Exportá `GOOGLE_CLIENT_ID` y `GOOGLE_CLIENT_SECRET`.
4. El correo de `BOOTSTRAP_OWNER_EMAIL` queda como primer usuario con rol dueño; el resto lo da de alta el dueño desde el panel.

## Tests

```bash
cd backend && ./mvnw verify     # requiere Docker (Testcontainers)
cd frontend && npm test
```

## Roadmap

- [ ] **R0 — Fundaciones:** repo, CI, base migrada, autenticación y esqueleto del frontend
- [ ] **R1 — Operación y costeo:** catálogo, insumos, recetas, costos fijos, pedidos con carga manual, tablero en tiempo real y pagos manuales
- [ ] **R2 — Asistente del dueño:** compras y gastos por WhatsApp y alerta de margen
- [ ] **R3 — Bot de clientes:** pedidos por WhatsApp con revisión humana, retiro programado y cobro anticipado
- [ ] **R4 — Gestión completa:** stock estimado con conteo, dashboard y canales externos

## Documentación

- [Arquitectura y estructura](docs/arquitectura.md)

## Licencia y autor

Todos los derechos reservados hasta definir una licencia.

Desarrollado por **<Tu nombre>** · [LinkedIn](https://www.linkedin.com/in/<usuario>) · [GitHub](https://github.com/<usuario>)
