package edu.uio.biblioteca.auth.model;

import java.time.LocalDateTime;

/** Fila de la tabla usuario: personal que inicia sesión en el front principal. */
public record Usuario(Long id, String cedula, String username, String nombre, String passwordHash, String rol,
                      boolean activo, LocalDateTime creadoEn) {

    public static final String ADMIN = "ADMIN";
    public static final String BIBLIOTECARIO = "BIBLIOTECARIO";
}
