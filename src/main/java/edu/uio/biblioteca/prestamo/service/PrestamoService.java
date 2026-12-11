package edu.uio.biblioteca.prestamo.service;

import edu.uio.biblioteca.prestamo.dto.PrestamoRequest;
import edu.uio.biblioteca.prestamo.dto.PrestamoResponse;

import java.util.List;

public interface PrestamoService {

    List<PrestamoResponse> listar(String estado);

    PrestamoResponse buscarPorId(long id);

    PrestamoResponse registrar(PrestamoRequest datos);

    PrestamoResponse registrarDevolucion(long id);
}
