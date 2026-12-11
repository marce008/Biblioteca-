package edu.uio.biblioteca.auth.dto;

import edu.uio.biblioteca.validacion.Cedula;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Datos para registrar un usuario del personal (solo lo hace un administrador). */
public record UsuarioRequest(
        @NotBlank(message = "La cédula es obligatoria.")
        @Cedula
        String cedula,

        @NotBlank(message = "El nombre es obligatorio.")
        @Size(min = 3, max = 120, message = "El nombre debe tener entre 3 y 120 caracteres.")
        @Pattern(regexp = "^[\\p{L} '-]+$", message = "El nombre solo admite letras y espacios.")
        String nombre,

        @NotBlank(message = "El usuario es obligatorio.")
        @Pattern(regexp = "^[a-zA-Z0-9._-]{3,50}$",
                message = "El usuario debe tener de 3 a 50 caracteres: letras, números, punto, guion o guion bajo.")
        String username,

        @NotBlank(message = "La contraseña es obligatoria.")
        @Size(min = 8, max = 100, message = "La contraseña debe tener entre 8 y 100 caracteres.")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "La contraseña debe tener al menos una letra y un número.")
        String password,

        @NotBlank(message = "Elige un rol.")
        @Pattern(regexp = "ADMIN|BIBLIOTECARIO", message = "El rol debe ser ADMIN o BIBLIOTECARIO.")
        String rol) {
}
