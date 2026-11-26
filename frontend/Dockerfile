# syntax=docker/dockerfile:1

# --- Build: Node 22 -> static files in /app/dist -----------------------------
FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci
COPY . .
RUN npm run build

# --- Runtime: Caddy serving the build ----------------------------------------
# The site config (HTTPS, /api proxy, SPA fallback, headers) is deploy/Caddyfile,
# mounted by deploy/compose.prod.yml. This image only carries the static files.
FROM caddy:2-alpine
COPY --from=build /app/dist /srv
