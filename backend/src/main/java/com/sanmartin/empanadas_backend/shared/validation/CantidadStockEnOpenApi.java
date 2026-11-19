package com.sanmartin.empanadas_backend.shared.validation;

import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.oas.models.media.Schema;
import org.springdoc.core.customizers.PropertyCustomizer;
import org.springframework.stereotype.Component;

import java.lang.annotation.Annotation;
import java.util.List;

/**
 * Marks every {@link CantidadStock} property as required in the OpenAPI contract. springdoc reads
 * {@code @NotNull} only when it is written on the field itself, not inside a composed constraint
 * (nor does it honor a meta {@code @Schema}); without this, the frontend's generated type would
 * turn a mandatory quantity into an optional one.
 */
@Component
class CantidadStockEnOpenApi implements PropertyCustomizer {

    @Override
    @SuppressWarnings("rawtypes")
    public Schema customize(Schema property, AnnotatedType type) {
        Schema padre = type.getParent();
        Annotation[] anotaciones = type.getCtxAnnotations();
        if (padre == null || type.getPropertyName() == null || anotaciones == null) {
            return property;
        }
        for (Annotation anotacion : anotaciones) {
            if (anotacion instanceof CantidadStock) {
                List<?> requeridos = padre.getRequired();
                if (requeridos == null || !requeridos.contains(type.getPropertyName())) {
                    padre.addRequiredItem(type.getPropertyName());
                }
                break;
            }
        }
        return property;
    }
}
