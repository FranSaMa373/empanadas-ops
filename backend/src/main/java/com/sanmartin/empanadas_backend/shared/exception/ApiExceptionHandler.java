package com.sanmartin.empanadas_backend.shared.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail accesoDenegado(AccessDeniedException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN,
                "No tenés permiso para esta operación");
        problem.setTitle("Prohibido");
        return problem;
    }

    @ExceptionHandler(DatoInvalidoException.class)
    ProblemDetail datoInvalido(DatoInvalidoException ex) {
        return problema(HttpStatus.BAD_REQUEST, "Datos inválidos", ex.getMessage());
    }

    @ExceptionHandler(NoEncontradoException.class)
    ProblemDetail noEncontrado(NoEncontradoException ex) {
        return problema(HttpStatus.NOT_FOUND, "No encontrado", ex.getMessage());
    }

    @ExceptionHandler(ConflictoException.class)
    ProblemDetail conflicto(ConflictoException ex) {
        return problema(HttpStatus.CONFLICT, "Conflicto", ex.getMessage());
    }

    @ExceptionHandler(PedidoNoProcesableException.class)
    ProblemDetail noProcesable(PedidoNoProcesableException ex) {
        return problema(HttpStatus.UNPROCESSABLE_CONTENT, "Pedido no procesable", ex.getMessage());
    }

    /**
     * Bean Validation on application services (@Validated): the same rules protect
     * every entry channel, not only REST. Field paths are omitted on purpose: they
     * expose method and parameter names, not the API contract.
     */
    @ExceptionHandler(ConstraintViolationException.class)
    ProblemDetail validacion(ConstraintViolationException ex) {
        String detalle = ex.getConstraintViolations().stream()
                .map(ConstraintViolation::getMessage)
                .distinct()
                .sorted()
                .collect(java.util.stream.Collectors.joining("; "));
        return problema(HttpStatus.BAD_REQUEST, "Datos inválidos", detalle);
    }

    /** Two people edited the same row at once (@Version): the second one must retry. */
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ProblemDetail edicionConcurrente(ObjectOptimisticLockingFailureException ex) {
        return problema(HttpStatus.CONFLICT, "Conflicto",
                "Otra persona modificó estos datos al mismo tiempo. Volvé a intentarlo.");
    }

    private static ProblemDetail problema(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        return problem;
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail inesperado(Exception ex) {
        log.error("Error no controlado", ex);

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
                "Ocurrió un error inesperado");
        problem.setTitle("Error interno");
        return problem;
    }


}