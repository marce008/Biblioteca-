package edu.uio.biblioteca.auth.dto;

import java.time.Instant;

/**
 * Respuesta del login: el token que el front envía en cada petición, los datos para mostrar y los segundos sin
 * actividad tras los cuales la sesión se cierra (el front y el servidor usan el mismo valor).
 */
public record LoginResponse(String token, Instant expira, String username, String nombre, String rol,
                            int inactividadSegundos) {
}
