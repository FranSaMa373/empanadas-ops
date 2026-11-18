package com.sanmartin.empanadas_backend.shared.idempotencia;

import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import com.sanmartin.empanadas_backend.shared.exception.PedidoNoProcesableException;
import jakarta.servlet.http.HttpServletRequest;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerMapping;
import tools.jackson.databind.ObjectMapper;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Runs an {@link Idempotente} controller method at most once per key and user.
 * <p>
 * It opens the transaction around the controller call, so the services' {@code @Transactional} join
 * it and the key is committed together with what the command did, or rolled back with it: an error
 * never leaves a key behind, and a stored key always has a committed command and its answer.
 */
@Component
class IdempotenciaInterceptor implements MethodInterceptor {

    static final String REUTILIZADA = "La clave de idempotencia ya se usó para otro pedido";

    /** The canonical text form only: {@code UUID.fromString} also accepts "1-1-1-1-1". */
    private static final Pattern UUID_CANONICO =
            Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    private final RegistroIdempotencia registro;
    private final UsuarioDelPedido usuario;
    private final TransactionTemplate transacciones;
    private final ObjectMapper json;
    private final Clock clock;

    IdempotenciaInterceptor(RegistroIdempotencia registro, UsuarioDelPedido usuario,
                            PlatformTransactionManager transactionManager, ObjectMapper json, Clock clock) {
        this.registro = registro;
        this.usuario = usuario;
        this.transacciones = new TransactionTemplate(transactionManager);
        this.json = json;
        this.clock = clock;
    }

    @Override
    public Object invoke(MethodInvocation invocation) throws Throwable {
        HttpServletRequest request = requestActual();
        UUID clave = clave(request.getHeader(Idempotente.ENCABEZADO));
        long usuarioId = usuario.id()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sesión inválida"));
        Method metodo = invocation.getMethod();
        String operacion = request.getMethod() + " " + request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        String hash = hash(request.getRequestURI(), cuerpo(invocation));
        int estado = estadoDe(metodo);
        Instant ahora = Instant.now(clock);

        try {
            return transacciones.execute(tx -> {
                Optional<RegistroIdempotencia.Guardada> guardada = registro.reservar(usuarioId, clave, operacion, hash,
                        estado, ahora, ahora.minus(Idempotente.VIGENCIA));
                if (guardada.isPresent()) {
                    return repetir(guardada.get(), operacion, hash, metodo);
                }
                Object respuesta = ejecutar(invocation);
                registro.responder(usuarioId, clave, respuesta == null ? null : json.writeValueAsString(respuesta));
                return respuesta;
            });
        } catch (FalloDelMetodo e) {
            throw e.getCause();
        }
    }

    /** The stored answer, as the method's return type: Spring MVC writes it exactly like the first time. */
    private Object repetir(RegistroIdempotencia.Guardada guardada, String operacion, String hash, Method metodo) {
        if (!guardada.operacion().equals(operacion) || !guardada.hashCuerpo().equals(hash)) {
            throw new PedidoNoProcesableException(REUTILIZADA);
        }
        if (guardada.respuesta() == null) {
            return null;
        }
        return json.readValue(guardada.respuesta(), json.getTypeFactory().constructType(metodo.getGenericReturnType()));
    }

    private static Object ejecutar(MethodInvocation invocation) {
        try {
            return invocation.proceed();
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable e) {
            throw new FalloDelMetodo(e);
        }
    }

    private static HttpServletRequest requestActual() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes atributos) {
            return atributos.getRequest();
        }
        throw new IllegalStateException("@Idempotente only works on web requests");
    }

    private static UUID clave(String encabezado) {
        if (encabezado == null || encabezado.isBlank()) {
            throw new DatoInvalidoException("Falta el encabezado " + Idempotente.ENCABEZADO);
        }
        if (!UUID_CANONICO.matcher(encabezado.strip()).matches()) {
            throw new DatoInvalidoException("El encabezado " + Idempotente.ENCABEZADO + " debe ser un UUID");
        }
        return UUID.fromString(encabezado.strip());
    }

    /** The {@code @RequestBody} argument as JSON (field order fixed by the record), or "" without one. */
    private String cuerpo(MethodInvocation invocation) {
        Parameter[] parametros = invocation.getMethod().getParameters();
        for (int i = 0; i < parametros.length; i++) {
            if (parametros[i].isAnnotationPresent(RequestBody.class)) {
                return json.writeValueAsString(invocation.getArguments()[i]);
            }
        }
        return "";
    }

    /** The concrete path goes in too: the same key to void purchase 7 and then purchase 8 is a 422. */
    private static String hash(String ruta, String cuerpo) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest((ruta + "\n" + cuerpo).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is mandatory in every JVM", e);
        }
    }

    private static int estadoDe(Method metodo) {
        ResponseStatus estado = AnnotatedElementUtils.findMergedAnnotation(metodo, ResponseStatus.class);
        return estado == null ? HttpStatus.OK.value() : estado.code().value();
    }

    /** Carries a checked exception out of the transaction callback; unwrapped right after. */
    private static final class FalloDelMetodo extends RuntimeException {
        FalloDelMetodo(Throwable causa) {
            super(causa);
        }
    }
}
