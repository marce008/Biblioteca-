package edu.uio.biblioteca.carga.dto;

/**
 * Una fila del CSV de préstamos = una línea de prestamo_detalle.
 * Las filas con el mismo {@code codigo} forman un solo préstamo (tabla prestamo) y se guardan juntas en una
 * transacción: si un libro no alcanza, no se guarda ninguna de esas filas.
 * El lector se indica por cédula y el libro por ISBN, que es lo que la persona conoce.
 */
public record FilaPrestamo(
        int fila,
        String codigo,
        String cedulaLector,
        String fechaDevolucion,
        String isbn,
        String cantidad) {
}
