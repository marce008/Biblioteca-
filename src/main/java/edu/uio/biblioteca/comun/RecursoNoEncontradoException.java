package edu.uio.biblioteca.comun;

/** El registro pedido no existe (404). */
public class RecursoNoEncontradoException extends RuntimeException {

    public RecursoNoEncontradoException(String mensaje) {
        super(mensaje);
    }
}
