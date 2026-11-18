package com.sanmartin.empanadas_backend.shared.validation;

import jakarta.validation.Constraint;
import jakarta.validation.OverridesAttribute;
import jakarta.validation.Payload;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.ANNOTATION_TYPE;
import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.ElementType.TYPE_USE;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

/**
 * A stock quantity as the request sends it: present, not negative, and within the columns'
 * numeric(18, 4). Each part reports its own message, as if the three were written by hand; a
 * field with its own wording overrides it ({@code falta}, {@code negativa}) instead of adding a
 * second {@code @NotNull}, so one missing value is still one error. A quantity that must be
 * above zero adds {@code @Positive} next to it.
 *
 * <p>springdoc does not look inside a composed constraint: {@link CantidadStockEnOpenApi} keeps
 * these fields required in the OpenAPI contract.
 */
@Documented
@Constraint(validatedBy = { })
@Target({METHOD, FIELD, ANNOTATION_TYPE, PARAMETER, TYPE_USE})
@Retention(RUNTIME)
@NotNull
@PositiveOrZero
@Digits(integer = 14, fraction = 4)
public @interface CantidadStock {

    @OverridesAttribute(constraint = NotNull.class, name = "message")
    String falta() default "Falta la cantidad";

    @OverridesAttribute(constraint = PositiveOrZero.class, name = "message")
    String negativa() default "La cantidad no puede ser negativa";

    @OverridesAttribute(constraint = Digits.class, name = "message")
    String digitos() default "La cantidad admite hasta 14 enteros y 4 decimales";

    /** Unused: each composing constraint reports its own message. */
    String message() default "";

    Class<?>[] groups() default { };

    Class<? extends Payload>[] payload() default { };
}
