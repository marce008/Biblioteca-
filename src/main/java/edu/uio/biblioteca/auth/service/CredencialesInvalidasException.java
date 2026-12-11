package edu.uio.biblioteca.auth.service;

/** Usuario o contraseña incorrectos (401). No se dice cuál de los dos falló. */
public class CredencialesInvalidasException extends RuntimeException {

    public CredencialesInvalidasException() {
        super("Usuario o contraseña incorrectos.");
    }
}
