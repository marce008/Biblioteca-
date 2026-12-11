package edu.uio.biblioteca.comun;

/** El usuario está autenticado pero su rol no le permite la operación (403). */
public class AccesoDenegadoException extends RuntimeException {

    public AccesoDenegadoException(String mensaje) {
        super(mensaje);
    }
}
