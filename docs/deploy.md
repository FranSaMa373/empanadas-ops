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

1. Entrar con ese usuario y **cambiar la contraseña** desde la app.
2. Crear los usuarios de los empleados.
3. Opcional: vaciar `BOOTSTRAP_OWNER_PASSWORD` en `.env.prod` (ya no se usa porque la tabla tiene usuarios) y aplicar con `dc up -d`.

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
