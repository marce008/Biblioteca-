package edu.uio.biblioteca.lector.repository;

import edu.uio.biblioteca.lector.dto.LectorResponse;
import edu.uio.biblioteca.lector.model.Lector;

import java.util.List;
import java.util.Optional;

public interface LectorRepository {

    /** Lectores con su número de préstamos activos, filtrados por nombre, apellido o cédula. */
    List<LectorResponse> listar(String texto);

    Optional<Lector> buscarPorId(long id);

    boolean existeCedula(String cedula);

    boolean existeCorreo(String correo);

    Lector insertar(Lector lector);
}
