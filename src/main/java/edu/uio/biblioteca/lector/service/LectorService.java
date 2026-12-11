package edu.uio.biblioteca.lector.service;

import edu.uio.biblioteca.lector.dto.LectorRequest;
import edu.uio.biblioteca.lector.dto.LectorResponse;

import java.util.List;

public interface LectorService {

    List<LectorResponse> listar(String texto);

    LectorResponse buscarPorId(long id);

    LectorResponse crear(LectorRequest datos);
}
