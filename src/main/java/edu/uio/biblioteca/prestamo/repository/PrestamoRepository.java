package edu.uio.biblioteca.prestamo.repository;

import edu.uio.biblioteca.prestamo.dto.PrestamoRequest;
import edu.uio.biblioteca.prestamo.dto.PrestamoResponse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface PrestamoRepository {

    List<PrestamoResponse> listar(String estado);

    Optional<PrestamoResponse> buscarPorId(long id);

    int contarActivos(long lectorId);

    /**
     * En UNA transacción: inserta el préstamo, sus detalles y descuenta los ejemplares.
     * Si un libro no tiene ejemplares suficientes, deshace todo (rollback). Devuelve el id.
     */
    long registrar(PrestamoRequest datos);

    /**
     * En UNA transacción: marca el préstamo como devuelto con su multa y repone los ejemplares.
     * Devuelve false si el préstamo ya estaba devuelto.
     */
    boolean registrarDevolucion(long id, LocalDate fecha, BigDecimal multa);
}
