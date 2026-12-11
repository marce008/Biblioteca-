package edu.uio.biblioteca.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank(message = "Escribe tu usuario.")
        @Size(max = 50, message = "El usuario tiene como máximo 50 caracteres.")
        String username,

        @NotBlank(message = "Escribe tu contraseña.")
        @Size(max = 200, message = "La contraseña es demasiado larga.")
        String password) {
}
