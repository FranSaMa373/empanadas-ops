package com.sanmartin.empanadas_backend.tablero;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A browser for the live board tests, over real HTTP: logs in (CSRF + form login), opens
 * {@code /api/pedidos/eventos} with that session, logs out.
 */
final class ClienteTablero {

    static final String EVENTOS = "/api/pedidos/eventos";
    static final Duration ESPERA = Duration.ofSeconds(5);

    private final int puerto;

    ClienteTablero(int puerto) {
        this.puerto = puerto;
    }

    URI uri(String path) {
        return URI.create("http://localhost:" + puerto + path);
    }

    /** A logged-in session: its own HTTP client and the {@code SESSION} cookie value. */
    record Sesion(HttpClient http, String cookie) {
    }

    Sesion iniciarSesion(String email, String password) throws Exception {
        HttpClient http = HttpClient.newHttpClient();
        String xsrf = xsrf(http, null);
        String form = "email=" + URLEncoder.encode(email, StandardCharsets.UTF_8) + "&password=" + password;
        HttpResponse<String> login = http.send(HttpRequest.newBuilder(uri("/api/auth/login"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("Cookie", "XSRF-TOKEN=" + xsrf).header("X-XSRF-TOKEN", xsrf)
                .POST(HttpRequest.BodyPublishers.ofString(form)).build(), HttpResponse.BodyHandlers.ofString());
        assertThat(login.statusCode()).as("login").isEqualTo(204);
        return new Sesion(http, cookie(login, "SESSION"));
    }

    /** {@code POST /api/auth/logout} with that session; returns the status. */
    int cerrarSesion(Sesion sesion) throws Exception {
        String xsrf = xsrf(sesion.http(), sesion.cookie());
        return sesion.http().send(HttpRequest.newBuilder(uri("/api/auth/logout"))
                .header("Cookie", "SESSION=" + sesion.cookie() + "; XSRF-TOKEN=" + xsrf)
                .header("X-XSRF-TOKEN", xsrf)
                .POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.discarding())
                .statusCode();
    }

    /** Opens the stream; the body stays open (read it only when the status is not 200). */
    HttpResponse<InputStream> abrir(Sesion sesion) throws Exception {
        return sesion.http().send(HttpRequest.newBuilder(uri(EVENTOS))
                .header("Accept", "text/event-stream").header("Cookie", "SESSION=" + sesion.cookie()).GET().build(),
                HttpResponse.BodyHandlers.ofInputStream());
    }

    /** Logs in and opens the stream; returns once the first frame arrived. */
    Suscripcion suscribir(String email, String password) throws Exception {
        Sesion sesion = iniciarSesion(email, password);
        return new Suscripcion(sesion, abrir(sesion));
    }

    private String xsrf(HttpClient http, String sesion) throws Exception {
        HttpRequest.Builder pedido = HttpRequest.newBuilder(uri("/api/auth/csrf")).GET();
        if (sesion != null) {
            pedido.header("Cookie", "SESSION=" + sesion);
        }
        return cookie(http.send(pedido.build(), HttpResponse.BodyHandlers.ofString()), "XSRF-TOKEN");
    }

    static String cookie(HttpResponse<?> r, String nombre) {
        return r.headers().allValues("Set-Cookie").stream()
                .filter(c -> c.startsWith(nombre + "="))
                .map(c -> c.substring(nombre.length() + 1, c.contains(";") ? c.indexOf(';') : c.length()))
                .filter(v -> !v.isEmpty())
                .findFirst().orElseThrow(() -> new AssertionError("no cookie " + nombre));
    }

    /** One open stream: a thread splits it into frames; comments (heartbeats) and events are kept apart. */
    static final class Suscripcion implements AutoCloseable {

        final Sesion sesion;
        final HttpResponse<InputStream> respuesta;
        final String primero;
        final BlockingQueue<String> eventos = new LinkedBlockingQueue<>();
        final CountDownLatch latido = new CountDownLatch(1);
        final CountDownLatch fin = new CountDownLatch(1);
        private final BlockingQueue<String> primeros = new LinkedBlockingQueue<>();

        Suscripcion(Sesion sesion, HttpResponse<InputStream> respuesta) throws InterruptedException {
            this.sesion = sesion;
            this.respuesta = respuesta;
            Thread lector = Thread.ofVirtual().start(this::leer);
            String inicial = respuesta.statusCode() == 200 ? primeros.poll(ESPERA.toMillis(), TimeUnit.MILLISECONDS) : null;
            if (respuesta.statusCode() == 200 && inicial == null) {
                lector.interrupt();
                throw new AssertionError("the stream sent nothing");
            }
            this.primero = inicial;
        }

        private void leer() {
            try (BufferedReader in = new BufferedReader(new InputStreamReader(respuesta.body(), StandardCharsets.UTF_8))) {
                StringBuilder marco = new StringBuilder();
                boolean primerMarco = true;
                for (String linea = in.readLine(); linea != null; linea = in.readLine()) {
                    if (!linea.isEmpty()) {
                        marco.append(marco.isEmpty() ? "" : "\n").append(linea);
                        continue;
                    }
                    String texto = marco.toString();
                    marco.setLength(0);
                    if (primerMarco) {
                        primerMarco = false;
                        primeros.add(texto);
                    } else if (texto.equals(":latido")) {
                        latido.countDown();
                    } else {
                        eventos.add(texto);
                    }
                }
            } catch (Exception ignored) {
                // closed by the test
            } finally {
                fin.countDown();
            }
        }

        String siguienteEvento() throws InterruptedException {
            String e = eventos.poll(ESPERA.toMillis(), TimeUnit.MILLISECONDS);
            assertThat(e).as("an event within %s", ESPERA).isNotNull();
            return e;
        }

        boolean termino() throws InterruptedException {
            return fin.await(ESPERA.toMillis(), TimeUnit.MILLISECONDS);
        }

        /** The client goes away: its connections are dropped. */
        @Override
        public void close() {
            sesion.http().shutdownNow();
        }
    }
}
