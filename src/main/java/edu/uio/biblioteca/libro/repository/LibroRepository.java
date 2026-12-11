package edu.uio.biblioteca.libro.repository;

import edu.uio.biblioteca.libro.model.Libro;

import java.util.List;
import java.util.Optional;

public interface LibroRepository {

    /** Página filtrada por texto (título, ISBN o autor) y género; ambos opcionales. */
    List<Libro> buscar(String texto, String genero, int desde, int cantidad);

    long contar(String texto, String genero);

    Optional<Libro> buscarPorId(long id);

    Optional<Libro> buscarPorIsbn(String isbn);

    boolean existeIsbn(String isbn, Long excluirId);

    /** Inserta y devuelve el libro con su id y fecha de creación. */
    Libro insertar(Libro libro);

    void actualizar(Libro libro);

    boolean eliminar(long id);

    boolean tienePrestamos(long id);
}
