package edu.uio.biblioteca.lector.dto;

import edu.uio.biblioteca.validacion.Cedula;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record LectorRequest(
        @NotBlank(message = "La cédula es obligatoria.")
        @Cedula
        String cedula,

        @NotBlank(message = "El nombre es obligatorio.")
        @Size(min = 2, max = 80, message = "El nombre debe tener entre 2 y 80 caracteres.")
        @Pattern(regexp = "^[\\p{L} '-]+$", message = "El nombre solo admite letras.")
        String nombre,

        @NotBlank(message = "El apellido es obligatorio.")
        @Size(min = 2, max = 80, message = "El apellido debe tener entre 2 y 80 caracteres.")
        @Pattern(regexp = "^[\\p{L} '-]+$", message = "El apellido solo admite letras.")
        String apellido,

        @NotBlank(message = "El correo es obligatorio.")
        @Size(max = 120, message = "El correo tiene como máximo 120 caracteres.")
        @Email(regexp = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$", message = "El correo no tiene un formato válido.")
        String correo,

        @Pattern(regexp = "^$|^0\\d{8,9}$", message = "El teléfono debe empezar por 0 y tener 9 o 10 dígitos.")
        String telefono) {
}
