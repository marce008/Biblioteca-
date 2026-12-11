package edu.uio.biblioteca.carga.dto;

/** Una fila del CSV de lectores. {@code fila} es el número de línea del archivo. */
public record FilaLector(
        int fila,
        String cedula,
        String nombre,
        String apellido,
        String correo,
        String telefono) {
}
