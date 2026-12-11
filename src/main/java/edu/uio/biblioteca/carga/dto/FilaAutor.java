package edu.uio.biblioteca.carga.dto;

/** Una fila del CSV de autores (tabla autor). {@code fila} es el número de línea del archivo. */
public record FilaAutor(int fila, String nombre, String nacionalidad) {
}
