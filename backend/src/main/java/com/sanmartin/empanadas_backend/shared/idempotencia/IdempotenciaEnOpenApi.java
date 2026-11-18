package com.sanmartin.empanadas_backend.shared.idempotencia;

import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.HeaderParameter;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;

/**
 * Declares the required {@value Idempotente#ENCABEZADO} header on every {@link Idempotente} operation of
 * the OpenAPI contract, so clients (and the frontend's generated types) see it without each controller
 * repeating a {@code @Parameter}.
 */
@Component
class IdempotenciaEnOpenApi implements OperationCustomizer {

    @Override
    public Operation customize(Operation operation, HandlerMethod handlerMethod) {
        if (handlerMethod.hasMethodAnnotation(Idempotente.class)) {
            operation.addParametersItem(new HeaderParameter()
                    .name(Idempotente.ENCABEZADO)
                    .required(true)
                    .description("UUID chosen by the client per submission: the same key and request run once "
                            + "(" + Idempotente.VIGENCIA.toHours() + " h); a retry answers the first result")
                    .schema(new StringSchema().format("uuid")));
        }
        return operation;
    }
}
