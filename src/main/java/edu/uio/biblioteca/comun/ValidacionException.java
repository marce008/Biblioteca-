package edu.uio.biblioteca.comun;

import java.util.LinkedHashMap;
import java.util.Map;

/** Datos inválidos según una regla de negocio (400). Lleva el mensaje de cada campo. */
public class ValidacionException extends RuntimeException {

    private final Map<String, String> errores;

    public ValidacionException(String campo, String mensaje) {
        this(Map.of(campo, mensaje));
    }

    public ValidacionException(Map<String, String> errores) {
        super(errores.values().iterator().next());
        this.errores = new LinkedHashMap<>(errores);
    }

    public Map<String, String> getErrores() {
        return errores;
    }
}
