package edu.uio.biblioteca.validacion;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Bean Validation: el campo debe ser un ISBN-13 real (ver {@link IsbnUtil}). Vacío lo controla @NotBlank. */
@Documented
@Constraint(validatedBy = Isbn13.Validador.class)
@Target({ElementType.FIELD, ElementType.RECORD_COMPONENT, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface Isbn13 {

    String message() default "El ISBN no es válido.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validador implements ConstraintValidator<Isbn13, String> {
        @Override
        public boolean isValid(String valor, ConstraintValidatorContext ctx) {
            if (valor == null || valor.isBlank()) {
                return true;
            }
            String motivo = IsbnUtil.motivoInvalido(valor);
            if (motivo == null) {
                return true;
            }
            ctx.disableDefaultConstraintViolation();
            ctx.buildConstraintViolationWithTemplate(motivo).addConstraintViolation();
            return false;
        }
    }
}
