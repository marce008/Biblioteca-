package edu.uio.biblioteca.autor.service;

import edu.uio.biblioteca.autor.dto.AutorRequest;
import edu.uio.biblioteca.autor.dto.AutorResponse;
import edu.uio.biblioteca.autor.model.Autor;

import java.util.List;

public interface AutorService {

    List<AutorResponse> listar();

    AutorResponse crear(AutorRequest datos);

    /**
     * Lo usa el SOAP: el sistema externo envía el autor por nombre.
     * Si ya existe lo reutiliza; si no, lo crea con la nacionalidad recibida.
     */
    Autor obtenerOCrear(AutorRequest datos);
}
