package edu.uio.biblioteca.libro.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Fila de la tabla libro, con el nombre del autor ya unido (JOIN). */
public record Libro(
        Long id,
        String isbn,
        String titulo,
        long autorId,
        String autorNombre,
        int anioPublicacion,
        String genero,
        BigDecimal precioReposicion,
        int ejemplaresTotal,
        int ejemplaresDisponibles,
        Origen origen,
        LocalDateTime creadoEn) {

    /** El mismo catálogo que el CHECK ck_libro_genero de bd.sql. */
    public static final List<String> GENEROS =
            List.of("NOVELA", "CUENTO", "POESIA", "ENSAYO", "HISTORIA", "CIENCIA", "INFANTIL", "TECNOLOGIA");

    public enum Origen {
        /** Registrado por el personal en el front principal. */
        BIBLIOTECA,
        /** Registrado por la Red Nacional de Bibliotecas por SOAP. */
        RED_NACIONAL
    }
}
