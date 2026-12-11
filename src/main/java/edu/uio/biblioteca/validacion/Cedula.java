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

/** Bean Validation: el campo debe ser una cédula ecuatoriana válida. Vacío lo controla @NotBlank. */
@Documented
@Constraint(validatedBy = Cedula.Validador.class)
@Target({ElementType.FIELD, ElementType.RECORD_COMPONENT, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface Cedula {

    String message() default "La cédula no es válida.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validador implements ConstraintValidator<Cedula, String> {
        @Override
        public boolean isValid(String valor, ConstraintValidatorContext ctx) {
            if (valor == null || valor.isBlank()) {
                return true;
            }
            String motivo = CedulaValidator.motivoInvalida(valor);
            if (motivo == null) {
                return true;
            }
            ctx.disableDefaultConstraintViolation();
            ctx.buildConstraintViolationWithTemplate(motivo).addConstraintViolation();
            return false;
        }
    }
}
