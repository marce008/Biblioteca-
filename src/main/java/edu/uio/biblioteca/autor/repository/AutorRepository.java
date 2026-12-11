package edu.uio.biblioteca.autor.repository;

import edu.uio.biblioteca.autor.dto.AutorResponse;
import edu.uio.biblioteca.autor.model.Autor;

import java.util.List;
import java.util.Optional;

public interface AutorRepository {

    /** Autores con cuántos libros tiene cada uno, ordenados por nombre. */
    List<AutorResponse> listarConTotales();

    Optional<Autor> buscarPorId(long id);

    /** Busca sin distinguir mayúsculas ni espacios sobrantes. */
    Optional<Autor> buscarPorNombre(String nombre);

    Autor guardar(Autor autor);
}
