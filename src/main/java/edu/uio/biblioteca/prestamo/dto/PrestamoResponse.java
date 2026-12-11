package edu.uio.biblioteca.prestamo.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record PrestamoResponse(
        Long id,
        Long lectorId,
        String lectorNombre,
        String lectorCedula,
        LocalDate fechaPrestamo,
        LocalDate fechaDevolucionPrevista,
        LocalDate fechaDevolucionReal,
        String estado,
        BigDecimal multa,
        boolean vencido,
        List<Detalle> detalles) {

    public record Detalle(Long libroId, String isbn, String titulo, int cantidad) {
    }
}
