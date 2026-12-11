package edu.uio.biblioteca.libro.service;

import edu.uio.biblioteca.comun.Pagina;
import edu.uio.biblioteca.libro.dto.LibroRequest;
import edu.uio.biblioteca.libro.dto.LibroResponse;
import edu.uio.biblioteca.libro.model.Libro;

/**
 * Reglas de negocio de los libros. La usan el controller REST y el endpoint SOAP:
 * las dos entradas pasan por las mismas reglas, no se duplican.
 */
public interface LibroService {

    Pagina<LibroResponse> listar(String texto, String genero, int pagina, int tamano);

    LibroResponse buscarPorId(long id);

    LibroResponse buscarPorIsbn(String isbn);

    LibroResponse crear(LibroRequest datos, Libro.Origen origen);

    LibroResponse actualizar(long id, LibroRequest datos);

    void eliminar(long id);
}
