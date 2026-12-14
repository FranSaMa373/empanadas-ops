# Deploy

Two ways to put Empanadas Ops on the internet:

- **[Free deploy (trial stage): Vercel + Render + Neon](#free-deploy-trial-stage-vercel--render--neon)**: zero cost, meant for a single user while the system is being tried. The backend sleeps when it is not used.
- **[Deploy on a VPS](#deploy-on-a-vps)**: Docker Compose + Caddy on your own server. It is the destination once the shop starts using it for real; [further down](#migrating-to-the-vps) is how to move the data.

UI labels are quoted in Spanish, as the app shows them, with an English gloss.

# Free deploy (trial stage): Vercel + Render + Neon

```
Navegador ──HTTPS──▶ Vercel (frontend, SPA) ──/api/*, /actuator/health──▶ Render (backend, Docker) ──TLS──▶ Neon (Postgres)
             un solo origen: https://<proyecto>.vercel.app                  free: 512 MB, se duerme        free: 1 GB, se suspende
```

(Browser → Vercel → Render → Neon; a single origin `https://<proyecto>.vercel.app`; Render free: 512 MB, sleeps; Neon free: 1 GB, suspends.)

The browser only talks to Vercel: Vercel forwards (rewrites) `/api/*` and `/actuator/health` to Render. That way everything is **a single origin**, and the session cookie (`SameSite=Lax`, `Secure`) and the CSRF cookie work just as behind Caddy, with no CORS. The frontend already uses relative paths (`/api/...`) everywhere.

| Piece | Service | File |
|---|---|---|
| Frontend | Vercel Hobby (free) | `frontend/vercel.json` + `frontend/middleware.ts` (backend URL in the project's `BACKEND_URL` variable) |
| Backend | Render, **Free** web service with Docker | `render.yaml`, `backend/Dockerfile` |
| Database | Neon **Free** | (connection string in Render's variables) |

Why Neon and not Render's Postgres: Render's free Postgres **is deleted after 30 days** (https://render.com/docs/free).

## 1. Accounts

Create an account (free; you can sign in with GitHub) on:

1. **Neon**: https://neon.com
2. **Render**: https://render.com
3. **Vercel**: https://vercel.com (Hobby plan)

Render and Vercel have to be able to read the GitHub repo (it is authorised when connecting the repo).

## 2. Database on Neon

1. **New project**: name `empanadas`, region **AWS US East 1 (N. Virginia)** (the same region as the backend on Render, `virginia` in `render.yaml`; every request queries the database and the distance shows), Postgres **18** if offered (the VPS compose uses 18; 17 also works).
2. In **Connect** choose the database (`neondb`) and the role, and **turn off "Connection pooling"**: you need the **direct** connection (the host **without** `-pooler`). Flyway takes a session *advisory lock* to migrate, and Neon recommends the direct connection for migrations and `pg_dump`; the pooler (PgBouncer in transaction mode) keeps no session state. With a single user and a pool of 5 connections the pooler is not needed.
3. Neon shows something like:

   ```
   postgresql://neondb_owner:CLAVE@ep-cool-darkness-123456.us-east-1.aws.neon.tech/neondb?sslmode=require&channel_binding=require
   ```

   Spring (pgJDBC) **does not accept** that format: user and password go separately, and of the parameters **only** `sslmode=require` stays (remove `channel_binding=require`). It ends up as:

   | Variable | Value |
   |---|---|
   | `DB_URL` | `jdbc:postgresql://ep-cool-darkness-123456.us-east-1.aws.neon.tech/neondb?sslmode=require` |
   | `DB_USERNAME` | `neondb_owner` |
   | `DB_PASSWORD` | `CLAVE` |

   - `sslmode=require` is mandatory: Neon refuses connections without TLS.
   - **Do not add `channelBinding=require`.** With pgJDBC 42.7.13 the deploy on Render did not start: "Invalid channelBinding value:". It is not needed: pgJDBC already negotiates *channel binding* by default when the server offers it (Neon does).
   - No port: it is the default 5432.
   - If the password has odd characters it does not matter: it goes in its own variable, not inside the URL.

Flyway creates every table (including Spring Session's) on the backend's first start; nothing has to be run by hand on Neon.

## 3. Backend on Render (Blueprint)

`render.yaml` (repo root) defines a single web service:

- Docker with `backend/Dockerfile` (`rootDir: backend`: only changes inside `backend/` trigger a deploy), plan `free`, region `virginia`.
- Auto-deploy on every commit to **`main`** (`autoDeployTrigger: commit`). What is in `dev` is not published until it is merged into `main`.
- Health check on `/actuator/health`; `SPRING_PROFILES_ACTIVE=prod` (`Secure` cookie, no Swagger, actuator health only, login rate limit, `no-store`).
- `PORT` is set by Render (10000) and the `prod` profile listens there (`server.port=${PORT:8080}`; on the VPS there is no `PORT` and it stays on 8080).
- Memory: the JVM options come from the `Dockerfile` (heap at 50 %, SerialGC, C1 only, compact object headers, `MALLOC_ARENA_MAX=2`), Tomcat with 20 threads and Hikari with 5 connections (`application-prod.properties`). Measured with `docker run -m 512m`: ~380 MiB after thousands of HTTP requests, with no memory pressure. To change it: the `JAVA_TOOL_OPTIONS` variable (full value), `SERVER_TOMCAT_THREADS_MAX` or `SPRING_DATASOURCE_HIKARI_MAXIMUMPOOLSIZE` on Render.

Steps:

1. On Render: **New → Blueprint**, choose the repo and the `main` branch. Render reads `render.yaml`.
2. Fill in the variables marked `sync: false` (Render asks for them **only this once**; afterwards they are changed in the service's *Environment*):
   - `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`: the ones from step 2.
   - `BOOTSTRAP_OWNER_EMAIL`, `BOOTSTRAP_OWNER_PASSWORD`: the first owner. A strong password, for example `openssl rand -base64 48 | tr -dc 'A-Za-z0-9' | cut -c1-32`. With `CHANGE_ME` the backend does not start (same as on the VPS).
3. **Apply**. The first build takes several minutes (Maven downloads dependencies) and so does the start: the free instance has **0.1 CPU**. Render waits up to 15 minutes for the health check to pass.
4. Note the service URL (at the top of the dashboard): `https://empanadas-backend.onrender.com` if the name was free, otherwise something like `https://empanadas-backend-xxxx.onrender.com`.
5. Test: `curl https://<url-de-render>/actuator/health` → `{"groups":["liveness","readiness"],"status":"UP"}`.

## 4. Frontend on Vercel

1. On Vercel: **Add New → Project**, import the repo and configure:
   - **Root Directory**: `frontend`
   - **Framework Preset**: Vite
   - **Build Command**: `npm run build`
   - **Output Directory**: `dist`
   - **Production Branch** (Settings → Git): `main`, same as Render.
   (Build and output are already in `vercel.json`; the Root Directory is chosen in the dashboard.)
2. **Environment variables** (Settings → Environment Variables, for Production and Preview):
   - **`BACKEND_URL`**: the Render URL from section 3, for example `https://empanadas-backend.onrender.com` (`https://`, no path; a trailing `/` is ignored). It is the **only** place where the backend URL lives: no file in the repo names it. It is read **on every request** by the middleware, so a change applies after a redeploy without rebuilding anything else. Without it, or with a URL that is not `https://`, every `/api` call and the health check answer **500** with "BACKEND_URL is missing or not https:// in this Vercel project.", which is the first thing to check if the app cannot sign in.
   - `VITE_NOMBRE_LOCAL` (optional): the shop's name on the login, the sidebar and the browser tab. Without it the app says "La Casa de las Empanadas".
   `VITE_NOMBRE_LOCAL` (and `VITE_DEMO_MODE`) are read **at build time**: after changing one, redeploy (Deployments → ⋯ → Redeploy).
3. **Deploy**. The app lives at `https://<proyecto>.vercel.app`.

What `frontend/middleware.ts` and `frontend/vercel.json` do (`vercel.json` cannot read variables and Vercel's git builds drop computed values in `vercel.ts`, so the URL is read by [Routing Middleware](https://vercel.com/docs/routing-middleware) at request time):

- `/api/:path*` and `/actuator/health` → the backend in `BACKEND_URL` (middleware rewrite: the browser URL does not change). With `x-vercel-enable-rewrite-caching: 0` Vercel **never** caches those responses (they are session data); the backend also sends `no-store`.
- Everything else that is not a build file → `index.html` (SPA routes). The rest of `/actuator/*` is not forwarded.
- `/assets/*` (hashed by Vite) is cached for a year; the same security headers as the `Caddyfile`. HTTPS is provided by Vercel.

## 5. First sign-in

1. Open `https://<proyecto>.vercel.app/actuator/health` and wait for `UP` (if the backend was asleep, see section 6).
2. Open `https://<proyecto>.vercel.app` and sign in with `BOOTSTRAP_OWNER_EMAIL` / `BOOTSTRAP_OWNER_PASSWORD`.
3. **Change the password** in **Mi cuenta** (My account; tap your name at the bottom of the menu): the current one and the new one twice (at least 10 characters, 3 digits, no spaces). Your other sessions are closed; this one stays. The alias the menu shows is also changed there. Afterwards you can delete `BOOTSTRAP_OWNER_PASSWORD` on Render (*Environment*): it is no longer used because the `usuario` table has data.
4. Create the employees' users (and another owner if needed) in **Configuración › Usuarios** (Settings › Users) (see [Users and passwords](#users-and-passwords) in section 5 of the VPS guide).
5. For the counter PC the same applies as on the VPS ([section 9](#9-counter-pc)) with the Vercel URL in `--app=`.

## 6. Cold start

- Render **puts the free service to sleep** after **15 minutes without HTTP requests** and wakes it with the next request; Render says waking takes "about one minute" (https://render.com/docs/free), but then the JVM has to start with 0.1 CPU: **measured locally with `--cpus 0.1`, ~4 minutes** until `UP`. With more CPU it starts in ~15 s.
- Vercel cuts a rewrite if the backend does not answer within **120 s** (`ROUTER_EXTERNAL_TARGET_ERROR`, https://vercel.com/docs/limits). So **the first requests after a nap can fail** with a connection error: wait and reload. To avoid it at the counter: open `https://<proyecto>.vercel.app/actuator/health` (or the app) **about 5 minutes before opening** the shop.
- While the app is open it does not sleep: the print queue queries the backend every 5 seconds (also with the tab in the background).
- Neon suspends the database after 5 minutes without activity and wakes it in a few hundred milliseconds: it does not show.
- When it sleeps, Render loses the local disk (it does not matter: everything is on Neon) and the login rate-limit counter, which lives in memory.

## 7. Login rate limit behind Vercel + Render

The backend counts failed attempts per client IP (5 every 15 minutes). In the `prod` profile it takes that IP from `X-Forwarded-For` and **only trusts proxies with an internal IP** (private network), so nobody can make up an IP. Vercel sends the visitor's real IP in `X-Forwarded-For` (https://vercel.com/docs/rewrites), but the request reaches Render **from a public Vercel IP**, which is not internal: Tomcat keeps **Vercel's outbound IP**, not the visitor's. In practice everyone coming in through `*.vercel.app` shares the counter (or a few counters, if Vercel goes out through several IPs).

- **What it implies:** with a single user it is acceptable. The risk is a nuisance, not access: someone who knows the URL can fail 5 times and **block login for 15 minutes** for everyone. Sessions already open (they last 30 days) keep working. Brute force is still limited to 5 attempts every 15 minutes per Vercel IP.
- **Whoever goes straight to `*.onrender.com`**, skipping Vercel, is counted by their own IP (whatever they prepend to `X-Forwarded-For` does not count: Tomcat takes the last non-internal IP).
- **What not to do:** do not simply trust Vercel IPs or `X-Real-IP`: the backend is also reachable directly at `onrender.com` and anyone could send that header forged and skip the limit.
- **If needed (more users):** have Vercel add a secret header to each rewrite and have the backend trust `X-Forwarded-For` only when the header matches (https://vercel.com/docs/rewrites, "Restricting your origin to Vercel traffic"). It needs backend code; on the VPS it does not happen because Caddy is on Docker's internal network.
- To check it once deployed: fail 5 times from the phone's mobile data and try from the wifi; if it also says "Demasiados intentos" (too many attempts), the counter is shared.

## 8. Backups

Neon free only keeps **6 hours** of history to restore (*instant restore*) and 1 manual snapshot (https://neon.com/docs/introduction/plans). There are no automatic daily backups as on the VPS: take a `pg_dump` by hand, for example once a week and before every big change. With Docker there is no need to install Postgres; use the **direct** connection in `postgresql://` format (Neon's, not the JDBC one):

```bash
mkdir -p backups-empanadas && chmod 700 backups-empanadas
read -rs PGPASSWORD && export PGPASSWORD      # pegar la clave de Neon (no queda en el historial)
docker run --rm -e PGPASSWORD -v "$PWD/backups-empanadas:/out" postgres:18 \
  pg_dump "postgresql://neondb_owner@ep-cool-darkness-123456.us-east-1.aws.neon.tech/neondb?sslmode=require" \
  -Fc --no-owner --no-acl -f "/out/neon-$(date +%Y%m%d-%H%M%S).dump"
ls -lh backups-empanadas/
```

(The `read -rs` line: paste Neon's password; it does not stay in the shell history.)

`pg_dump` has to be the same major version as the database or newer: `postgres:18` works for Neon 17 and 18. Dumps contain all the data (password hashes, salaries): keep them somewhere private.

## 9. Free plan limits

| | Limit | What happens |
|---|---|---|
| Render | 512 MB RAM, 0.1 CPU | Slow start (section 6). |
| Render | Sleeps after 15 min without requests | Cold start. |
| Render | 750 instance hours per month | A single service awake all month is ~720 h: enough. If they run out, Render suspends the service until the next month. |
| Neon | 1 GB of data | Plenty for the trial stage. |
| Neon | 100 CU-hours per month (~400 h with the minimum compute of 0.25 CU) | The database is only active while the backend is awake (use + 15 min). Using it ~10 h a day fits; leaving the app open 24 h does not. See *Usage* on Neon. |
| Neon | 5 GB of transfer per month | Plenty for one user. |
| Vercel | 120 s per rewrite | See section 6. |

Do not use "ping" services to keep Render awake: with the backend awake all day the database does not suspend either and Neon's CU-hours run out.

## 10. Updating

Merge into `main` and push: Render rebuilds the backend (if something in `backend/` changed) and Vercel the frontend, **in every installation** (the shop, the demo, any other shop of section 12): they all follow `main` and differ only in their variables. New Flyway migrations are applied on their own at startup. Before an update with migrations, take a `pg_dump` (section 8).

## 11. Demo instance

A public demo for visitors is **one more installation** (section 12): its own Neon project, Render service and Vercel project, built from the same `main` as the shop. It never shares a database, a service or a domain with the shop; it differs only in its variables.

**What the `demo` profile does** (backend; without it nothing of this happens):

- When the app is ready, it creates the users `duenio@demo.com` (Dueño) and `empleado@demo.com` (Empleado), password `empanadas123`, together with the data, and recreates them if they are missing only in a database that holds the demo marker. A database with business data and no marker (the shop's, if the profile were turned on by mistake) never gets these public accounts.
- On a freshly migrated database it loads fictitious data **once**: supplies, ~3 months of purchases from made-up wholesalers with rising prices, recipes, tarifas and combos, fixed costs, opening hours (Thursday to Sunday), ~4 weeks of orders with payments and stock movements, daily cash closes, and a few open orders today for the board. Dates are relative to the day it loads. A marker (`demo.datos_cargados` in `configuracion`) keeps restarts from loading again. If the database already has business data without the marker, it loads nothing and logs a warning; if loading fails, it logs an error and the app starts anyway.
- Nobody can deactivate, change the role, rename or set the password of the two demo accounts, not even their own **Mi cuenta** (409 "Las cuentas de demostración no se pueden modificar."). Users that visitors create stay manageable. (There is no email change in the app.)

**Run it locally** against an empty database of its own (never your development one: with data in it, the loader skips):

```bash
docker run -d --name empanadas-demo-db -e POSTGRES_DB=demo -e POSTGRES_USER=demo -e POSTGRES_PASSWORD=demo \
  -p 5433:5432 postgres:18
cd backend
DB_URL=jdbc:postgresql://localhost:5433/demo DB_USERNAME=demo DB_PASSWORD=demo \
  SPRING_PROFILES_ACTIVE=demo ./mvnw spring-boot:run
# frontend, in another terminal: VITE_DEMO_MODE=true npm run dev
```

**Deploy** (same steps as sections 2–4, with new accounts' resources):

1. **Neon**: a new project (e.g. `empanadas-demo`), direct connection, same variables as section 2.
2. **Render**: a new web service (**New → Web Service**, not the Blueprint, whose service name belongs to the shop), branch `main`: Docker, Root Directory `backend`, plan Free, region Virginia, health check `/actuator/health`. Environment: `SPRING_PROFILES_ACTIVE=prod,demo` and the demo's `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`. **No `BOOTSTRAP_OWNER_*`**: the demo users replace them, and `prod` starts without them. Both Render services count against the same 750 free hours per month (section 9).
3. **Vercel**: a new project from the same repo, Root Directory `frontend`, Production Branch **`main`** (the same as the shop), with the environment variables **`BACKEND_URL=https://empanadas-demo-backend.onrender.com`** (the demo's Render URL) and **`VITE_DEMO_MODE=true`** (read at build time: it shows the one-click demo login). There is no `demo` branch: the demo is updated with every merge into `main`, like the shop.
4. Open the demo URL, wait for the backend to wake up (section 6) and log in with **Entrar como Dueño**.

## 12. Adding an installation (a new shop)

Each shop gets **its own installation**: its own database, backend and frontend, built from the same `main`. Nothing is shared between shops and no code changes per shop: everything that differs is a variable. During the trial stage every piece is on a free plan; nothing here needs a paid service.

1. **Neon**: a new project (e.g. `empanadas-<local>`), direct connection; note `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` as in section 2.
2. **Render**: **New → Web Service** (not the Blueprint, whose service name belongs to the first shop), the repo, branch **`main`**: Docker, Root Directory `backend`, plan Free, region Virginia, health check `/actuator/health`. Environment:
   - `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`: the ones from step 1.
   - `SPRING_PROFILES_ACTIVE=prod`.
   - `BOOTSTRAP_OWNER_EMAIL`, `BOOTSTRAP_OWNER_PASSWORD`: the shop's first owner, with a strong password (section 3). They are used only while the `usuario` table is empty; afterwards the owner manages users from the app.

   Note the service URL (`https://<servicio>.onrender.com`) and wait for `/actuator/health` to answer `UP`. Every free Render service of the same account shares the 750 hours per month (section 9): with several shops awake many hours a day they run out, and that is the moment to move to the VPS.
3. **Vercel**: **Add New → Project**, the same repo, Root Directory `frontend`, Production Branch `main`. Environment variables (section 4): **`BACKEND_URL`** = the URL from step 2 and **`VITE_NOMBRE_LOCAL`** = the shop's name. Deploy.
4. **First sign-in** as in section 5, with the `BOOTSTRAP_OWNER_*` of step 2. Give the shop its `https://<proyecto>.vercel.app`.

**Updates** reach every installation on their own: a merge into `main` makes each Render service and each Vercel project redeploy (section 10). Migrations run in each backend at its own start, against its own database; take a `pg_dump` of each one first (section 8).

**Next step after the alpha:** the [VPS deploy](#deploy-on-a-vps) (Docker Compose + Caddy) is where installations go when the free plans fall short; [Migrating to the VPS](#migrating-to-the-vps) moves one installation's data.

## Migrating to the VPS

When the shop starts using it for real, the data moves from Neon to the VPS compose:

1. Prepare the VPS with the [guide below](#deploy-on-a-vps), steps 1 to 3, and the `.env.prod` of step 4, **without** starting the full stack yet.
2. Stop using the app and take a final `pg_dump` of Neon (section 8). Copy it to the VPS, for example with `scp neon-AAAAMMDD-HHMMSS.dump usuario@IP-DEL-VPS:`.
3. On the VPS, from `deploy/`, start only the database and restore (the `-T` and the `<` pass the file through standard input):

   ```bash
   dc up -d postgres backup
   dc exec -T backup bash -c '
     export PGUSER=$POSTGRES_USER PGPASSWORD=$POSTGRES_PASSWORD
     dropdb --force --if-exists "$POSTGRES_DB" &&
     createdb "$POSTGRES_DB" &&
     pg_restore --no-owner --no-acl -d "$POSTGRES_DB"' < ~/neon-AAAAMMDD-HHMMSS.dump
   ```

   `--no-owner --no-acl` drops Neon's roles (`neondb_owner`, `neon_superuser`): the tables end up owned by the compose user.
4. Start everything: `dc up -d --build`. Flyway sees the migrations already applied and carries on; users and passwords are the same as on Neon (`BOOTSTRAP_OWNER_*` is not used because the `usuario` table has data). Sessions travel in the dump, but the domain changes: you have to sign in again.
5. Change the counter PC's shortcut to the new domain. Afterwards the Render service, the Vercel project and the Neon project can be deleted (keep the last dump first).

# Deploy on a VPS

Guide to put Empanadas Ops on the internet on **a single VPS** with Docker Compose and Caddy.
The backend and Postgres live on the VPS; ticket printing stays on the counter PC with Chrome.

```
Internet ──443/80──▶ Caddy ──/api/*, /actuator/health──▶ backend:8080 ──▶ postgres:5432
                      └── resto: frontend (SPA)            (red interna)     (red interna, sin puerto público)
                                                           backup ──pg_dump diario──▶ deploy/backups/
```

(Caddy sends the rest to the frontend SPA; the backend and Postgres are on the internal network, Postgres without a public port; the backup service writes a daily `pg_dump` to `deploy/backups/`.)

Files:

| File | What it is |
|---|---|
| `deploy/compose.prod.yml` | Production stack: `postgres`, `backend`, `caddy`, `backup`. |
| `deploy/Caddyfile` | Automatic HTTPS for `DOMAIN`, proxy of `/api/*` and `/actuator/health`, SPA, compression and security headers. |
| `deploy/env.prod.example` | Configuration template. Copied to `deploy/.env.prod` (ignored by git). |
| `deploy/backup.sh` | Script of the `backup` service (daily dump and retention). |
| `backend/Dockerfile`, `frontend/Dockerfile` | Images. The frontend one is Caddy with the Vite build in `/srv`. |

`deploy/docker-compose.yml` is still for development only (local Postgres on 5432) and is not used on the VPS.

## 1. VPS

- **Size:** 2 GB of RAM and 1–2 vCPU are enough for one shop (backend ~500 MB, Postgres ~100 MB, Caddy ~20 MB). 20 GB of disk. With 1 GB it is tight: add 1–2 GB of swap.
- **System:** Ubuntu 24.04 LTS or Debian 12.
- **Docker:** install Docker Engine and the Compose plugin from Docker's official repository (https://docs.docker.com/engine/install/). Compose 2.24 or newer is required (`docker compose version`).
- **Time zone:** the containers use `America/Argentina/Buenos_Aires`; the backup runs at 03:30 in that zone.

## 2. DNS

Create an **A** record (and **AAAA** if the VPS has IPv6) for the domain or subdomain, for example `empanadas.midominio.com`, pointing to the VPS IP. Wait for it to resolve (`dig +short empanadas.midominio.com`) **before** the first start: Caddy requests the Let's Encrypt certificate on startup and needs the domain to already point to the VPS and port 80 to be open.

## 3. Firewall

Open only **22** (SSH), **80** (HTTP, Let's Encrypt challenge and redirect) and **443** (HTTPS, TCP and UDP for HTTP/3). Everything else closed, also in the provider's firewall if it has one.

```bash
sudo ufw default deny incoming
sudo ufw default allow outgoing
sudo ufw allow 22/tcp
sudo ufw allow 80/tcp
sudo ufw allow 443/tcp
sudo ufw allow 443/udp
sudo ufw enable
```

Careful: ports published by Docker bypass the `ufw` rules. That is why the production compose **publishes only 80 and 443** (Caddy); Postgres and the backend have no published ports and Postgres is on an internal network with no outbound access.

Recommended: log in over SSH with a key and disable password login.

## 4. First start

```bash
git clone <url-del-repo> empanadas-ops
cd empanadas-ops/deploy
cp env.prod.example .env.prod
chmod 600 .env.prod
nano .env.prod
```

In `.env.prod`:

- `DOMAIN`: the domain from step 2.
- `POSTGRES_PASSWORD` and `DB_PASSWORD`: **the same** strong password.
- `BOOTSTRAP_OWNER_EMAIL` and `BOOTSTRAP_OWNER_PASSWORD`: the first owner user.
- Replace every `CHANGE_ME`. With the `prod` profile the backend **does not start** if `DB_PASSWORD` or `BOOTSTRAP_OWNER_PASSWORD` still contain `CHANGE_ME` (the error in `dc logs backend` says which). To generate strong passwords (one per value):

```bash
openssl rand -base64 48 | tr -dc 'A-Za-z0-9' | cut -c1-32
```

Every command in this guide is run from `deploy/`. An alias helps:

```bash
alias dc='docker compose --env-file .env.prod -f compose.prod.yml'
```

(`--env-file` passes `DOMAIN` to Caddy; the services read `.env.prod` on their own.)

Build and start:

```bash
dc up -d --build
dc ps
```

The backend takes between 30 and 90 seconds to become `healthy` (Flyway applies the migrations the first time); Caddy starts only once the backend is `healthy`. Check:

```bash
curl https://empanadas.midominio.com/actuator/health
# {"groups":["liveness","readiness"],"status":"UP"}
```

and open `https://empanadas.midominio.com` in the browser.

## 5. Initial owner user

If the `usuario` table is empty, the backend creates at startup an owner with `BOOTSTRAP_OWNER_EMAIL` and `BOOTSTRAP_OWNER_PASSWORD`. Then:

1. Sign in with that user and **change the password** in **Mi cuenta** (My account; tap your name at the bottom of the menu).
2. Create the employees' users in **Configuración › Usuarios** (Settings › Users).
3. Optional: empty `BOOTSTRAP_OWNER_PASSWORD` in `.env.prod` (it is no longer used because the table has users) and apply with `dc up -d`.

### Users and passwords

The same on the VPS and on the free deploy:

- **Password rule** (every new password: your own, one set by an owner, and the initial one): at least 10 characters, at least 3 digits and no spaces. The initial owner's (`BOOTSTRAP_OWNER_PASSWORD`) is not validated.
- **Mi cuenta** (My account; any user, by tapping their name at the bottom of the menu): change the alias the menu shows and your own password (it asks for the current one). Changing it closes that person's other sessions; the one on the device where it was changed stays.
- **Configuración › Usuarios** (Settings › Users; owners only): create users (email, alias, role Dueño (owner) or Empleado (employee) and initial password), edit the alias, change the role, deactivate / reactivate, and **set a new password** for someone who forgot theirs (the key icon; then hand it to them). Deactivating, changing the role or setting a new password **closes that person's sessions**: they sign in again with the new password or the new role.
- Nobody can deactivate themselves, and there is always at least one active owner: the app does not allow deactivating the last one or turning them into an employee.
- **If the only owner forgot their password** there is nobody to reset it from the app. With data in the `usuario` table, `BOOTSTRAP_OWNER_*` is not used again; you have to create a new BCrypt hash and update it in the database by hand (`update usuario set password_hash = ... where email = ...`), with a backup first.

## 6. Updating

```bash
cd empanadas-ops
git pull
cd deploy
dc up -d --build
docker image prune -f
```

Compose rebuilds the images and recreates only the containers that changed. New Flyway migrations are applied on their own when the backend starts. Before a big update, take a manual backup (section 7).

While the backend restarts (under a minute) the app does not respond: update outside opening hours.

## 7. Backups

The `backup` service runs a `pg_dump` (custom format, compressed) **every day at 03:30** and keeps the **last 14** in `deploy/backups/` on the VPS (ignored by git). Dumps are first written as `.partial` and renamed when finished, so there is never a half-written one with the final name.

Dumps contain all the data (password hashes, salaries): the script creates them with `umask 077` and leaves `backups/` at `700`, so they belong to root and only root reads them. On the VPS you look at them with `sudo`.

Manual backup at any time:

```bash
dc exec backup bash /usr/local/bin/backup.sh now
sudo ls -lh backups/
```

Check whether the daily backup ran:

```bash
dc logs --tail 20 backup
```

**Copy the backups off the VPS.** If the VPS is lost, so are the dumps that only live there. From another machine, for example once a week:

```bash
rsync -av --rsync-path='sudo rsync' usuario@IP-DEL-VPS:empanadas-ops/deploy/backups/ ./backups-empanadas/
chmod 700 ./backups-empanadas
```

(`--rsync-path='sudo rsync'` because the dumps belong to root; it requires passwordless `sudo` for `rsync`, or running it as root.)

### Restore drill (do it once a month)

Restores the latest dump into a separate database, without touching production:

```bash
dc exec backup bash -c '
  f=$(ls -1t /backups/*.dump | head -1); echo "Probando $f"
  export PGUSER=$POSTGRES_USER PGPASSWORD=$POSTGRES_PASSWORD
  createdb simulacro &&
  pg_restore --no-owner -d simulacro "$f" &&
  psql -d simulacro -c "select count(*) as usuarios from usuario" \
                    -c "select max(version) as ultima_migracion from flyway_schema_history";
  dropdb simulacro'
```

If it shows the users and the latest migration, the backup works.

### Real restore

This **replaces** the current data with the dump's:

```bash
dc stop backend
dc exec backup bash -c '
  f=/backups/empanadas-AAAAMMDD-HHMMSS.dump   # elegir el dump
  export PGUSER=$POSTGRES_USER PGPASSWORD=$POSTGRES_PASSWORD
  dropdb --force "$POSTGRES_DB" &&
  createdb "$POSTGRES_DB" &&
  pg_restore --no-owner -d "$POSTGRES_DB" "$f"'
dc start backend
```

(Set `f` to the dump you choose.) Open sessions are lost (they live in the database): you have to sign in again.

## 8. Logs

```bash
dc logs -f backend           # Spring
dc logs -f caddy             # accesos y certificados
dc logs --tail 50 postgres
dc logs --tail 20 backup
dc ps                        # estado y healthchecks
docker stats --no-stream     # memoria y CPU
```

(Caddy's log shows access and certificates; `dc ps` shows state and health checks; `docker stats` memory and CPU.)

Docker logs rotate on their own (3 files of 10 MB per service), so they do not fill the disk.

## 9. Counter PC

The app runs on the VPS; the counter PC only needs Chrome and internet. Tickets print on the 80 mm thermal printer connected to that PC.

1. Install the 80 mm thermal printer's driver and set it as the **default printer** in Windows/Linux, with 80 mm paper.
2. Open Chrome once normally, print a test ticket from the app and in the preview choose that printer, margins "None" and no headers or footers. Chrome remembers that setting.
3. Create a shortcut that opens the app with silent printing (no print dialog):

   ```
   "C:\Program Files\Google\Chrome\Application\chrome.exe" --kiosk-printing --app=https://empanadas.midominio.com
   ```

   `--kiosk-printing` sends every print straight to the default printer. Add `--kiosk` for full screen with no easy way out. Chrome has to be **completely closed** (also in the background) for it to take the shortcut's options.
4. Put the shortcut in the PC's startup.

## 10. Risks

- **Without internet in the shop, the system is read-only.** The app, the database and the login are in the cloud: if the shop's internet goes down, the screens keep showing what was already loaded and board moves are queued until it comes back, but new orders cannot be taken nor tickets printed. Have a plan B (paper pad, mobile data as a backup with a 4G router or the phone as a hotspot) and enter the orders later.
- **If the VPS goes down, too.** Check `dc ps` at any problem; with `restart: unless-stopped` the services come back on their own after a VPS reboot.
- **Backups only on the VPS are not enough.** Copy them off (section 7) and do the restore drill.
- **`.env.prod` has the passwords.** Do not push it to the repo (it is in `.gitignore`), keep it at `chmod 600` and store a copy in a password manager.
