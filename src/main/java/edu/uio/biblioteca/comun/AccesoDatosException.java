package edu.uio.biblioteca.comun;

/** Falla técnica al hablar con PostgreSQL (500). El detalle va al log, no al cliente. */
public class AccesoDatosException extends RuntimeException {

    public AccesoDatosException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
