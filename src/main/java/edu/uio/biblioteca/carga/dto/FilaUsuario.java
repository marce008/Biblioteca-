package edu.uio.biblioteca.carga.dto;

/**
 * Una fila del CSV de usuarios (tabla usuario). Solo la puede cargar un administrador.
 * La contraseña llega en texto y se guarda como hash BCrypt (con sal propia), igual que en el formulario.
 */
public record FilaUsuario(int fila, String cedula, String nombre, String username, String password, String rol) {
}
