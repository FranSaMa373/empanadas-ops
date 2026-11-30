# syntax=docker/dockerfile:1

# --- Build: JDK 25 + Maven wrapper -------------------------------------------
FROM eclipse-temurin:25-jdk AS build
WORKDIR /workspace

# Wrapper and pom first so the dependency layer is reused when only src changes.
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw
COPY src src
RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw -B -q -DskipTests package \
 && cp target/empanadas-backend-*.jar /workspace/app.jar

# --- Runtime: JRE 25, non-root -----------------------------------------------
FROM eclipse-temurin:25-jre

# curl only for the container healthcheck.
RUN apt-get update \
 && apt-get install -y --no-install-recommends curl \
 && rm -rf /var/lib/apt/lists/* \
 && groupadd --system app \
 && useradd --system --gid app --home-dir /app --shell /usr/sbin/nologin app

WORKDIR /app
COPY --from=build --chown=app:app /workspace/app.jar app.jar

# JVM sized for small containers (512 MB on Render free, 768 MB in the VPS compose).
# Measured under -m 512m: ~380 MiB anon RSS after 7k requests, no reclaim pressure.
# - heap at 50% of the limit leaves room for metaspace, code cache and thread stacks;
# - SerialGC, C1 only (TieredStopAtLevel=1: no C2 compiler arenas, less CPU on a
#   0.1 CPU instance) and compact object headers keep the footprint small;
# - MALLOC_ARENA_MAX=2 stops glibc from growing one malloc arena per thread.
# Override JAVA_TOOL_OPTIONS (whole value) from compose or render.yaml to change it.
ENV SPRING_PROFILES_ACTIVE=prod \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=50 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:+UseCompactObjectHeaders -Xss512k -XX:ReservedCodeCacheSize=48m -XX:+ExitOnOutOfMemoryError" \
    MALLOC_ARENA_MAX=2 \
    TZ=America/Argentina/Buenos_Aires

USER app
# 8080 by default; the prod profile listens on $PORT when set (Render injects 10000).
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=3 \
  CMD curl -fsS "http://localhost:${PORT:-8080}/actuator/health" || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
