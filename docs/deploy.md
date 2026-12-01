# Deploy

Dos formas de poner Empanadas Ops en internet:

- **[Deploy gratis (etapa de prueba): Vercel + Render + Neon](#deploy-gratis-etapa-de-prueba-vercel--render--neon)**: costo cero, pensado para un solo usuario mientras se prueba el sistema. El backend se duerme cuando no se usa.
- **[Deploy en un VPS](#deploy-en-un-vps)**: Docker Compose + Caddy en un servidor propio. Es el destino cuando el local empiece a usarlo en serio; [más abajo](#migrar-al-vps) está cómo pasar los datos.

# Deploy gratis (etapa de prueba): Vercel + Render + Neon

```
Navegador ──HTTPS──▶ Vercel (frontend, SPA) ──/api/*, /actuator/health──▶ Render (backend, Docker) ──TLS──▶ Neon (Postgres)
             un solo origen: https://<proyecto>.vercel.app                  free: 512 MB, se duerme        free: 1 GB, se suspende
```

El navegador solo habla con Vercel: Vercel reenvía (rewrite) `/api/*` y `/actuator/health` a Render. Así todo es **un solo origen** y la cookie de sesión (`SameSite=Lax`, `Secure`) y la cookie CSRF funcionan igual que detrás de Caddy, sin CORS. El frontend ya usa rutas relativas (`/api/...`) en todos lados.

| Pieza | Servicio | Archivo |
|---|---|---|
| Frontend | Vercel Hobby (gratis) | `frontend/vercel.json` |
| Backend | Render, web service **Free** con Docker | `render.yaml`, `backend/Dockerfile` |
| Base | Neon **Free** | (connection string en las variables de Render) |

Por qué Neon y no la Postgres de Render: la Postgres gratis de Render **se borra a los 30 días** (https://render.com/docs/free).

## 1. Cuentas

Crear cuenta (gratis, se puede entrar con GitHub) en:

1. **Neon**: https://neon.com
2. **Render**: https://render.com
3. **Vercel**: https://vercel.com (plan Hobby)

Render y Vercel tienen que poder leer el repo de GitHub (se autoriza al conectar el repo).

## 2. Base en Neon

1. **New project**: nombre `empanadas`, región **AWS US East 1 (N. Virginia)** (la misma región que el backend en Render, `virginia` en `render.yaml`; cada pedido consulta la base y la distancia se nota), Postgres **18** si lo ofrece (el compose del VPS usa 18; 17 también anda).
2. En **Connect** elegir la base (`neondb`) y el rol, y **desactivar "Connection pooling"**: hace falta la conexión **directa** (el host **sin** `-pooler`). Flyway toma un *advisory lock* de sesión para migrar, y Neon recomienda la directa para migraciones y `pg_dump`; el pooler (PgBouncer en modo transacción) no mantiene estado de sesión. Con un solo usuario y un pool de 5 conexiones no hace falta el pooler.
3. Neon muestra algo así:

   ```
   postgresql://neondb_owner:CLAVE@ep-cool-darkness-123456.us-east-1.aws.neon.tech/neondb?sslmode=require&channel_binding=require
   ```

   Spring (pgJDBC) **no acepta** ese formato: usuario y clave van aparte, y de los parámetros queda **solo** `sslmode=require` (sacar `channel_binding=require`). Queda así:

   | Variable | Valor |
   |---|---|
   | `DB_URL` | `jdbc:postgresql://ep-cool-darkness-123456.us-east-1.aws.neon.tech/neondb?sslmode=require` |
   | `DB_USERNAME` | `neondb_owner` |
   | `DB_PASSWORD` | `CLAVE` |

   - `sslmode=require` es obligatorio: Neon rechaza conexiones sin TLS.
   - **No agregar `channelBinding=require`.** Con pgJDBC 42.7.13 el deploy en Render no arrancó: "Invalid channelBinding value:". No hace falta: pgJDBC ya negocia el *channel binding* por defecto cuando el servidor lo ofrece (Neon lo ofrece).
   - Sin puerto: es el 5432 por defecto.
   - Si la clave tiene caracteres raros no importa: va en su propia variable, no dentro de la URL.

Flyway crea todas las tablas (incluidas las de Spring Session) en el primer arranque del backend; no hay que correr nada a mano en Neon.

## 3. Backend en Render (Blueprint)

`render.yaml` (raíz del repo) define un único web service:

- Docker con `backend/Dockerfile` (`rootDir: backend`: solo los cambios dentro de `backend/` disparan un deploy), plan `free`, región `virginia`.
- Auto-deploy en cada commit a **`main`** (`autoDeployTrigger: commit`). Lo que está en `dev` no se publica hasta mergearlo a `main`.
- Health check en `/actuator/health`; `SPRING_PROFILES_ACTIVE=prod` (cookie `Secure`, sin Swagger, actuator solo health, rate limit del login, `no-store`).
- `PORT` lo pone Render (10000) y el perfil `prod` escucha ahí (`server.port=${PORT:8080}`; en el VPS no hay `PORT` y sigue en 8080).
- Memoria: las opciones de la JVM vienen del `Dockerfile` (heap al 50 %, SerialGC, solo C1, compact object headers, `MALLOC_ARENA_MAX=2`), Tomcat con 20 hilos y Hikari con 5 conexiones (`application-prod.properties`). Medido con `docker run -m 512m`: ~380 MiB después de miles de pedidos HTTP, sin presión de memoria. Para cambiarlo: variable `JAVA_TOOL_OPTIONS` (valor completo), `SERVER_TOMCAT_THREADS_MAX` o `SPRING_DATASOURCE_HIKARI_MAXIMUMPOOLSIZE` en Render.

Pasos:

1. En Render: **New → Blueprint**, elegir el repo y la rama `main`. Render lee `render.yaml`.
2. Completar las variables marcadas `sync: false` (Render las pide **solo esta vez**; después se cambian en *Environment* del servicio):
   - `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`: los del paso 2.
   - `BOOTSTRAP_OWNER_EMAIL`, `BOOTSTRAP_OWNER_PASSWORD`: el primer dueño. Contraseña fuerte, por ejemplo `openssl rand -base64 48 | tr -dc 'A-Za-z0-9' | cut -c1-32`. Con `CHANGE_ME` el backend no arranca (lo mismo que en el VPS).
3. **Apply**. El primer build tarda varios minutos (Maven baja dependencias) y el arranque también: la instancia free tiene **0,1 CPU**. Render espera hasta 15 minutos a que el health check dé OK.
4. Anotar la URL del servicio (arriba en el dashboard): `https://empanadas-backend.onrender.com` si el nombre estaba libre, si no algo como `https://empanadas-backend-xxxx.onrender.com`.
5. Probar: `curl https://<url-de-render>/actuator/health` → `{"groups":["liveness","readiness"],"status":"UP"}`.

## 4. Frontend en Vercel

1. **Si la URL de Render no es exactamente `https://empanadas-backend.onrender.com`**: cambiarla en `frontend/vercel.json`, en los dos `destination` de `rewrites` (`/api/:path*` y `/actuator/health`), commitear y pushear. Es el **único** lugar donde está la URL del backend.
2. En Vercel: **Add New → Project**, importar el repo y configurar:
   - **Root Directory**: `frontend`
   - **Framework Preset**: Vite
   - **Build Command**: `npm run build`
   - **Output Directory**: `dist`
   - **Production Branch** (Settings → Git): `main`, igual que Render.
   (Build y output ya están en `vercel.json`; el Root Directory se elige en el dashboard.) No hace falta ninguna variable de entorno.
3. **Deploy**. La app queda en `https://<proyecto>.vercel.app`.

Qué hace `frontend/vercel.json`:

- `/api/:path*` y `/actuator/health` → backend en Render (rewrite: la URL del navegador no cambia). Con `x-vercel-enable-rewrite-caching: 0` Vercel **nunca** cachea esas respuestas (son datos de la sesión); el backend además manda `no-store`.
- Todo lo demás que no sea un archivo del build → `index.html` (rutas de la SPA). El resto de `/actuator/*` no se reenvía.
- `/assets/*` (con hash de Vite) se cachea un año; mismos headers de seguridad que el `Caddyfile`. El HTTPS lo pone Vercel.

## 5. Primer ingreso

1. Abrir `https://<proyecto>.vercel.app/actuator/health` y esperar `UP` (si el backend dormía, ver sección 6).
2. Abrir `https://<proyecto>.vercel.app` y entrar con `BOOTSTRAP_OWNER_EMAIL` / `BOOTSTRAP_OWNER_PASSWORD`.
3. **Cambiar la contraseña** en **Mi cuenta** (tocar tu nombre abajo en el menú): la actual y la nueva dos veces (mínimo 10 caracteres, 3 números, sin espacios). Tus otras sesiones se cierran; esta sigue. Ahí también se cambia el alias que muestra el menú. Después se puede borrar `BOOTSTRAP_OWNER_PASSWORD` en Render (*Environment*): ya no se usa porque la tabla `usuario` tiene datos.
4. Crear los usuarios de los empleados (y otro dueño si hace falta) en **Configuración › Usuarios** (ver [Usuarios y contraseñas](#usuarios-y-contraseñas) en la sección 5 del VPS).
5. Para la PC del mostrador vale lo mismo que en el VPS ([sección 9](#9-pc-del-mostrador)) con la URL de Vercel en `--app=`.

## 6. Arranque en frío

- Render **duerme** el servicio free después de **15 minutos sin pedidos HTTP** y lo despierta con el siguiente pedido; Render dice que despertar tarda "about one minute" (https://render.com/docs/free), pero después la JVM tiene que arrancar con 0,1 CPU: **medido localmente con `--cpus 0.1`, ~4 minutos** hasta `UP`. Con más CPU arranca en ~15 s.
- Vercel corta un rewrite si el backend no contesta en **120 s** (`ROUTER_EXTERNAL_TARGET_ERROR`, https://vercel.com/docs/limits). Así que **los primeros pedidos después de una siesta pueden fallar** con error de conexión: esperar y recargar. Para no sufrirlo en el mostrador: abrir `https://<proyecto>.vercel.app/actuator/health` (o la app) **unos 5 minutos antes de abrir** el local.
- Mientras la app está abierta no se duerme: la cola de impresión consulta el backend cada 5 segundos (también con la pestaña en segundo plano).
- Neon suspende la base después de 5 minutos sin actividad y la despierta en unos cientos de milisegundos: no se nota.
- Al dormirse, Render pierde el disco local (no importa: todo está en Neon) y el contador del rate limit del login, que vive en memoria.

## 7. Rate limit del login detrás de Vercel + Render

El backend cuenta los intentos fallidos por IP del cliente (5 cada 15 minutos). En el perfil `prod` toma esa IP de `X-Forwarded-For` y **solo confía en proxies con IP interna** (red privada), para que nadie pueda inventarse una IP. Vercel manda la IP real del visitante en `X-Forwarded-For` (https://vercel.com/docs/rewrites), pero el pedido llega a Render **desde una IP pública de Vercel**, que no es interna: Tomcat se queda con **la IP de salida de Vercel**, no con la del visitante. En la práctica todos los que entran por `*.vercel.app` comparten el contador (o unos pocos, si Vercel sale por varias IPs).

- **Qué implica:** con un solo usuario es aceptable. El riesgo es de molestia, no de acceso: alguien que conozca la URL puede fallar 5 veces y **bloquear el login por 15 minutos** para todos. Las sesiones ya abiertas (duran 30 días) siguen funcionando. La fuerza bruta sigue limitada a 5 intentos cada 15 minutos por IP de Vercel.
- **Quien vaya directo a `*.onrender.com`** salteando Vercel queda contado por su propia IP (lo que agregue al principio de `X-Forwarded-For` no cuenta: Tomcat toma la última IP no interna).
- **Qué no hacer:** no confiar en IPs de Vercel ni en `X-Real-IP` sin más: el backend también es accesible directo en `onrender.com` y cualquiera podría mandar ese header falso y saltearse el límite.
- **Si hace falta (más usuarios):** que Vercel agregue un header secreto a cada rewrite y que el backend solo crea en `X-Forwarded-For` cuando el header coincide (https://vercel.com/docs/rewrites, "Restricting your origin to Vercel traffic"). Requiere código en el backend; en el VPS no pasa porque Caddy está en la red interna de Docker.
- Para comprobarlo una vez deployado: fallar 5 veces desde los datos del celular y probar desde el wifi; si también dice "Demasiados intentos", el contador es compartido.

## 8. Backups

Neon free solo guarda **6 horas** de historial para restaurar (*instant restore*) y 1 snapshot manual (https://neon.com/docs/introduction/plans). No hay backups diarios automáticos como en el VPS: hacer un `pg_dump` a mano, por ejemplo una vez por semana y antes de cada cambio grande. Con Docker no hace falta instalar Postgres; usar la conexión **directa** en formato `postgresql://` (el de Neon, no el JDBC):

```bash
mkdir -p backups-empanadas && chmod 700 backups-empanadas
read -rs PGPASSWORD && export PGPASSWORD      # pegar la clave de Neon (no queda en el historial)
docker run --rm -e PGPASSWORD -v "$PWD/backups-empanadas:/out" postgres:18 \
  pg_dump "postgresql://neondb_owner@ep-cool-darkness-123456.us-east-1.aws.neon.tech/neondb?sslmode=require" \
  -Fc --no-owner --no-acl -f "/out/neon-$(date +%Y%m%d-%H%M%S).dump"
ls -lh backups-empanadas/
```

`pg_dump` tiene que ser de la misma versión mayor que la base o más nuevo: `postgres:18` sirve para Neon 17 y 18. Los dumps tienen todos los datos (hashes de contraseñas, sueldos): guardarlos en un lugar privado.

## 9. Límites del plan gratis

| | Límite | Qué pasa |
|---|---|---|
| Render | 512 MB RAM, 0,1 CPU | Arranque lento (sección 6). |
| Render | Se duerme a los 15 min sin pedidos | Arranque en frío. |
| Render | 750 horas de instancia por mes | Un solo servicio despierto todo el mes son ~720 h: alcanza. Si se terminan, Render suspende el servicio hasta el mes siguiente. |
| Neon | 1 GB de datos | Sobra para la etapa de prueba. |
| Neon | 100 CU-horas por mes (~400 h con el compute mínimo de 0,25 CU) | La base solo está activa mientras el backend está despierto (uso + 15 min). Usarla ~10 h por día entra; dejar la app abierta las 24 h no. Ver *Usage* en Neon. |
| Neon | 5 GB de transferencia por mes | Sobra para un usuario. |
| Vercel | 120 s por rewrite | Ver sección 6. |

No usar servicios de "ping" para que Render no se duerma: con el backend despierto todo el día la base tampoco se suspende y se terminan las CU-horas de Neon.

## 10. Actualizar

Mergear a `main` y pushear: Render reconstruye el backend (si cambió algo en `backend/`) y Vercel el frontend. Las migraciones nuevas de Flyway se aplican solas al arrancar. Antes de una actualización con migraciones, hacer un `pg_dump` (sección 8).

## Migrar al VPS

Cuando el local empiece a usarlo en serio, se pasan los datos de Neon al compose del VPS:

1. Preparar el VPS con la [guía de abajo](#deploy-en-un-vps), pasos 1 a 3, y el `.env.prod` del paso 4, **sin** levantar el stack completo todavía.
2. Dejar de usar la app y hacer un `pg_dump` final de Neon (sección 8). Copiarlo al VPS, por ejemplo con `scp neon-AAAAMMDD-HHMMSS.dump usuario@IP-DEL-VPS:`.
3. En el VPS, desde `deploy/`, levantar solo la base y restaurar (el `-T` y el `<` pasan el archivo por la entrada estándar):

   ```bash
   dc up -d postgres backup
   dc exec -T backup bash -c '
     export PGUSER=$POSTGRES_USER PGPASSWORD=$POSTGRES_PASSWORD
     dropdb --force --if-exists "$POSTGRES_DB" &&
     createdb "$POSTGRES_DB" &&
     pg_restore --no-owner --no-acl -d "$POSTGRES_DB"' < ~/neon-AAAAMMDD-HHMMSS.dump
   ```

   `--no-owner --no-acl` descarta los roles de Neon (`neondb_owner`, `neon_superuser`): las tablas quedan del usuario del compose.
4. Levantar todo: `dc up -d --build`. Flyway ve las migraciones ya aplicadas y sigue; los usuarios y contraseñas son los mismos que en Neon (el `BOOTSTRAP_OWNER_*` no se usa porque la tabla `usuario` tiene datos). Las sesiones viajan en el dump, pero el dominio cambia: hay que volver a iniciar sesión.
5. Cambiar el acceso directo de la PC del mostrador al dominio nuevo. Después se pueden borrar el servicio de Render, el proyecto de Vercel y el de Neon (guardar antes el último dump).

# Deploy en un VPS

Guía para poner Empanadas Ops en internet en **un solo VPS** con Docker Compose y Caddy.
El backend y Postgres viven en el VPS; la impresión de tickets sigue en la PC del mostrador con Chrome.

```
Internet ──443/80──▶ Caddy ──/api/*, /actuator/health──▶ backend:8080 ──▶ postgres:5432
                      └── resto: frontend (SPA)            (red interna)     (red interna, sin puerto público)
                                                           backup ──pg_dump diario──▶ deploy/backups/
```

Archivos:

| Archivo | Qué es |
|---|---|
| `deploy/compose.prod.yml` | Stack de producción: `postgres`, `backend`, `caddy`, `backup`. |
| `deploy/Caddyfile` | HTTPS automático para `DOMAIN`, proxy de `/api/*` y `/actuator/health`, SPA, compresión y headers de seguridad. |
| `deploy/env.prod.example` | Plantilla de configuración. Se copia a `deploy/.env.prod` (ignorado por git). |
| `deploy/backup.sh` | Script del servicio `backup` (dump diario y retención). |
| `backend/Dockerfile`, `frontend/Dockerfile` | Imágenes. La del frontend es Caddy con el build de Vite en `/srv`. |

`deploy/docker-compose.yml` sigue siendo solo para desarrollo (Postgres local en el 5432) y no se usa en el VPS.

## 1. VPS

- **Tamaño:** 2 GB de RAM y 1–2 vCPU alcanzan para un local (backend ~500 MB, Postgres ~100 MB, Caddy ~20 MB). 20 GB de disco. Con 1 GB anda justo: agregar swap de 1–2 GB.
- **Sistema:** Ubuntu 24.04 LTS o Debian 12.
- **Docker:** instalar Docker Engine y el plugin Compose desde el repositorio oficial de Docker (https://docs.docker.com/engine/install/). Hace falta Compose 2.24 o más nuevo (`docker compose version`).
- **Zona horaria:** los contenedores usan `America/Argentina/Buenos_Aires`; el backup corre a las 03:30 de esa hora.

## 2. DNS

Crear un registro **A** (y **AAAA** si el VPS tiene IPv6) del dominio o subdominio, por ejemplo `empanadas.midominio.com`, apuntando a la IP del VPS. Esperar a que resuelva (`dig +short empanadas.midominio.com`) **antes** del primer arranque: Caddy pide el certificado de Let's Encrypt al iniciar y necesita que el dominio ya apunte al VPS y que el puerto 80 esté abierto.

## 3. Firewall

Abrir solo **22** (SSH), **80** (HTTP, desafío de Let's Encrypt y redirección) y **443** (HTTPS, TCP y UDP para HTTP/3). Todo lo demás cerrado, también en el firewall del proveedor si tiene uno.

```bash
sudo ufw default deny incoming
sudo ufw default allow outgoing
sudo ufw allow 22/tcp
sudo ufw allow 80/tcp
sudo ufw allow 443/tcp
sudo ufw allow 443/udp
sudo ufw enable
```

Ojo: los puertos que publica Docker saltean las reglas de `ufw`. Por eso el compose de producción **solo publica 80 y 443** (Caddy); Postgres y el backend no tienen puertos publicados y Postgres está en una red interna sin salida.

Recomendado: entrar por SSH con clave y desactivar el login con contraseña.

## 4. Primer arranque

```bash
git clone <url-del-repo> empanadas-ops
cd empanadas-ops/deploy
cp env.prod.example .env.prod
chmod 600 .env.prod
nano .env.prod
```

En `.env.prod`:

- `DOMAIN`: el dominio del paso 2.
- `POSTGRES_PASSWORD` y `DB_PASSWORD`: **la misma** contraseña fuerte.
- `BOOTSTRAP_OWNER_EMAIL` y `BOOTSTRAP_OWNER_PASSWORD`: el primer usuario dueño.
- Reemplazar todos los `CHANGE_ME`. Con el perfil `prod` el backend **no arranca** si `DB_PASSWORD` o `BOOTSTRAP_OWNER_PASSWORD` todavía contienen `CHANGE_ME` (el error en `dc logs backend` dice cuál). Para generar contraseñas fuertes (una por valor):

```bash
openssl rand -base64 48 | tr -dc 'A-Za-z0-9' | cut -c1-32
```

Todos los comandos de esta guía se corren desde `deploy/`. Conviene un alias:

```bash
alias dc='docker compose --env-file .env.prod -f compose.prod.yml'
```

(`--env-file` le pasa `DOMAIN` a Caddy; los servicios leen `.env.prod` por su cuenta.)

Construir y levantar:

```bash
dc up -d --build
dc ps
```

El backend tarda entre 30 y 90 segundos en quedar `healthy` (Flyway aplica las migraciones la primera vez); Caddy arranca recién cuando el backend está `healthy`. Verificar:

```bash
curl https://empanadas.midominio.com/actuator/health
# {"groups":["liveness","readiness"],"status":"UP"}
```

y abrir `https://empanadas.midominio.com` en el navegador.

## 5. Usuario dueño inicial

Si la tabla `usuario` está vacía, el backend crea al arrancar un dueño con `BOOTSTRAP_OWNER_EMAIL` y `BOOTSTRAP_OWNER_PASSWORD`. Después:

1. Entrar con ese usuario y **cambiar la contraseña** en **Mi cuenta** (tocar tu nombre abajo en el menú).
2. Crear los usuarios de los empleados en **Configuración › Usuarios**.
3. Opcional: vaciar `BOOTSTRAP_OWNER_PASSWORD` en `.env.prod` (ya no se usa porque la tabla tiene usuarios) y aplicar con `dc up -d`.

### Usuarios y contraseñas

Lo mismo en el VPS y en el deploy gratis:

- **Regla de contraseña** (toda contraseña nueva: la propia, la que pone un dueño y la inicial): mínimo 10 caracteres, al menos 3 números y ningún espacio. La del dueño inicial (`BOOTSTRAP_OWNER_PASSWORD`) no se valida.
- **Mi cuenta** (cualquier usuario, tocando su nombre abajo en el menú): cambiar el alias que muestra el menú y la contraseña propia (pide la actual). Al cambiarla se cierran las otras sesiones de esa persona; la del equipo donde la cambió sigue.
- **Configuración › Usuarios** (solo dueños): crear usuarios (email, alias, rol Dueño o Empleado y contraseña inicial), editar el alias, cambiar el rol, desactivar / reactivar y **poner una contraseña nueva** a alguien que se la olvidó (ícono de la llave; después pasársela). Desactivar, cambiar el rol o poner una contraseña nueva **cierra las sesiones** de esa persona: vuelve a entrar con la contraseña nueva o el rol nuevo.
- Nadie puede desactivarse a sí mismo, y siempre queda al menos un dueño activo: la app no deja desactivar ni pasar a empleado al último.
- **Si el único dueño olvidó su contraseña** no hay quien se la resetee desde la app. Con la tabla `usuario` con datos, `BOOTSTRAP_OWNER_*` no se vuelve a usar; hay que crear un hash BCrypt nuevo y actualizarlo en la base a mano (`update usuario set password_hash = ... where email = ...`), con un backup antes.

## 6. Actualizar

```bash
cd empanadas-ops
git pull
cd deploy
dc up -d --build
docker image prune -f
```

Compose reconstruye las imágenes y recrea solo los contenedores que cambiaron. Las migraciones nuevas de Flyway se aplican solas al arrancar el backend. Antes de una actualización grande, hacer un backup manual (sección 7).

Durante el reinicio del backend (menos de un minuto) la app no responde: actualizar fuera del horario de atención.

## 7. Backups

El servicio `backup` hace un `pg_dump` (formato custom, comprimido) **todos los días a las 03:30** y guarda los **últimos 14** en `deploy/backups/` del VPS (ignorado por git). Los dumps se escriben primero como `.partial` y se renombran al terminar, así nunca queda uno a medias con el nombre final.

Los dumps tienen todos los datos (hashes de contraseñas, sueldos): el script los crea con `umask 077` y deja `backups/` en `700`, así que pertenecen a root y solo root los lee. En el VPS se miran con `sudo`.

Backup manual en cualquier momento:

```bash
dc exec backup bash /usr/local/bin/backup.sh now
sudo ls -lh backups/
```

Ver si el backup diario anduvo:

```bash
dc logs --tail 20 backup
```

**Copiar los backups fuera del VPS.** Si se pierde el VPS se pierden también los dumps que estén solo ahí. Desde otra máquina, por ejemplo una vez por semana:

```bash
rsync -av --rsync-path='sudo rsync' usuario@IP-DEL-VPS:empanadas-ops/deploy/backups/ ./backups-empanadas/
chmod 700 ./backups-empanadas
```

(`--rsync-path='sudo rsync'` porque los dumps son de root; requiere `sudo` sin contraseña para `rsync` o correrlo como root.)

### Simulacro de restauración (hacerlo una vez al mes)

Restaura el último dump en una base aparte, sin tocar la de producción:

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

Si muestra los usuarios y la última migración, el backup sirve.

### Restauración real

Esto **reemplaza** los datos actuales por los del dump:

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

Las sesiones abiertas se pierden (viven en la base): hay que volver a iniciar sesión.

## 8. Logs

```bash
dc logs -f backend           # Spring
dc logs -f caddy             # accesos y certificados
dc logs --tail 50 postgres
dc logs --tail 20 backup
dc ps                        # estado y healthchecks
docker stats --no-stream     # memoria y CPU
```

Los logs de Docker rotan solos (3 archivos de 10 MB por servicio), así que no llenan el disco.

## 9. PC del mostrador

La app corre en el VPS; la PC del mostrador solo necesita Chrome e internet. Los tickets se imprimen en la impresora térmica de 80 mm conectada a esa PC.

1. Instalar el driver de la impresora térmica de 80 mm y ponerla como **impresora predeterminada** de Windows/Linux, con papel de 80 mm.
2. Abrir Chrome una vez de forma normal, imprimir un ticket de prueba desde la app y en la vista previa elegir esa impresora, márgenes "Ninguno" y sin encabezados ni pies de página. Chrome recuerda esa configuración.
3. Crear un acceso directo que abra la app con impresión silenciosa (sin el diálogo de imprimir):

   ```
   "C:\Program Files\Google\Chrome\Application\chrome.exe" --kiosk-printing --app=https://empanadas.midominio.com
   ```

   `--kiosk-printing` manda cada impresión directo a la impresora predeterminada. Agregar `--kiosk` si se quiere pantalla completa sin salida fácil. Chrome tiene que estar **completamente cerrado** (también en segundo plano) para que tome las opciones del acceso directo.
4. Poner el acceso directo en el inicio automático de la PC.

## 10. Riesgos

- **Sin internet en el local no hay sistema.** La app, la base y el login están en el VPS: si se corta internet en el local no se pueden tomar pedidos ni imprimir tickets. Tener un plan B (talonario en papel, datos del celular como respaldo con un router 4G o el celular como hotspot) y cargar los pedidos después.
- **Si se cae el VPS también.** Revisar `dc ps` ante cualquier problema; con `restart: unless-stopped` los servicios vuelven solos después de un reinicio del VPS.
- **Backups solo en el VPS no alcanzan.** Copiarlos afuera (sección 7) y hacer el simulacro de restauración.
- **`.env.prod` tiene las contraseñas.** No subirlo al repo (está en `.gitignore`), dejarlo con `chmod 600` y guardar una copia en un gestor de contraseñas.
