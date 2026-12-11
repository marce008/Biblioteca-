package edu.uio.biblioteca.carga.dto;

/**
 * Una fila del CSV de libros tal como viene del archivo: todo es texto, así un "dos mil" en el año
 * se informa como error de esa fila en vez de romper la lectura del lote.
 * {@code fila} es el número de línea del archivo, para que el usuario la encuentre.
 */
public record FilaLibro(
        int fila,
        String isbn,
        String titulo,
        String autor,
        String nacionalidadAutor,
        String anioPublicacion,
        String genero,
        String precioReposicion,
        String ejemplares) {
}
