package edu.uio.biblioteca.libro.dto;

import edu.uio.biblioteca.libro.model.Libro;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Lo que el API devuelve de un libro. No expone la entidad tal cual: el contrato no cambia si la tabla cambia. */
public record LibroResponse(
        Long id,
        String isbn,
        String titulo,
        Long autorId,
        String autorNombre,
        Integer anioPublicacion,
        String genero,
        BigDecimal precioReposicion,
        Integer ejemplaresTotal,
        Integer ejemplaresDisponibles,
        String origen,
        LocalDateTime creadoEn) {

    public static LibroResponse de(Libro l) {
        return new LibroResponse(l.id(), l.isbn(), l.titulo(), l.autorId(), l.autorNombre(), l.anioPublicacion(),
                l.genero(), l.precioReposicion(), l.ejemplaresTotal(), l.ejemplaresDisponibles(),
                l.origen().name(), l.creadoEn());
    }
}
