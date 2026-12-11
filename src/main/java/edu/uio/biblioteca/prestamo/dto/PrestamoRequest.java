package edu.uio.biblioteca.prestamo.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/** Nuevo préstamo: un lector, la fecha en que debe devolver y de 1 a 5 libros (FormArray en el front). */
public record PrestamoRequest(
        @NotNull(message = "Elige un lector.")
        @Positive(message = "Elige un lector.")
        Long lectorId,

        @NotNull(message = "La fecha de devolución es obligatoria.")
        @Future(message = "La fecha de devolución debe ser posterior a hoy.")
        LocalDate fechaDevolucionPrevista,

        @NotEmpty(message = "Agrega al menos un libro.")
        @Size(max = 5, message = "Un préstamo lleva como máximo 5 libros distintos.")
        List<@Valid Detalle> detalles) {

    public record Detalle(
            @NotNull(message = "Elige un libro.")
            @Positive(message = "Elige un libro.")
            Long libroId,

            @NotNull(message = "Indica la cantidad.")
            @Min(value = 1, message = "La cantidad mínima es 1.")
            @Max(value = 5, message = "La cantidad máxima es 5.")
            Integer cantidad) {
    }
}
