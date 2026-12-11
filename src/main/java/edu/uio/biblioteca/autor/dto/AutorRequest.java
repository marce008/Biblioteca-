package edu.uio.biblioteca.autor.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AutorRequest(
        @NotBlank(message = "El nombre del autor es obligatorio.")
        @Size(min = 2, max = 120, message = "El nombre debe tener entre 2 y 120 caracteres.")
        @Pattern(regexp = "^[\\p{L} .'-]+$", message = "El nombre solo admite letras, espacios, puntos y guiones.")
        String nombre,

        @NotBlank(message = "La nacionalidad es obligatoria.")
        @Size(min = 3, max = 60, message = "La nacionalidad debe tener entre 3 y 60 caracteres.")
        @Pattern(regexp = "^[\\p{L} ]+$", message = "La nacionalidad solo admite letras.")
        String nacionalidad) {
}
