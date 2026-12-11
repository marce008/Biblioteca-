package edu.uio.biblioteca.auth.dto;

import java.time.Instant;

/** Respuesta del login: el token que el front envía en cada petición y los datos para mostrar. */
public record LoginResponse(String token, Instant expira, String username, String nombre, String rol) {
}
