package edu.uio.biblioteca.libro.dto;

import edu.uio.biblioteca.validacion.Isbn13;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Datos para crear o editar un libro. Las mismas reglas se aplican a lo que llega
 * por REST (con @Valid) y por SOAP (el endpoint llama al Validator con este DTO).
 */
public record LibroRequest(
        @NotBlank(message = "El ISBN es obligatorio.")
        @Isbn13
        String isbn,

        @NotBlank(message = "El título es obligatorio.")
        @Size(min = 2, max = 200, message = "El título debe tener entre 2 y 200 caracteres.")
        String titulo,

        @NotNull(message = "Elige un autor.")
        @Positive(message = "Elige un autor.")
        Long autorId,

        @NotNull(message = "El año de publicación es obligatorio.")
        @Min(value = 1450, message = "El año no puede ser anterior a 1450 (imprenta de Gutenberg).")
        @Max(value = 2100, message = "El año no es válido.")
        Integer anioPublicacion,

        @NotBlank(message = "Elige un género.")
        @Pattern(regexp = "NOVELA|CUENTO|POESIA|ENSAYO|HISTORIA|CIENCIA|INFANTIL|TECNOLOGIA",
                message = "El género no está en el catálogo.")
        String genero,

        @NotNull(message = "El precio de reposición es obligatorio.")
        @DecimalMin(value = "0.00", message = "El precio no puede ser negativo.")
        @DecimalMax(value = "9999.99", message = "El precio no puede superar 9999,99.")
        @Digits(integer = 4, fraction = 2, message = "El precio admite como máximo 2 decimales.")
        BigDecimal precioReposicion,

        @NotNull(message = "Indica cuántos ejemplares hay.")
        @Min(value = 0, message = "Los ejemplares no pueden ser negativos.")
        @Max(value = 1000, message = "Como máximo 1000 ejemplares.")
        Integer ejemplaresTotal) {
}
