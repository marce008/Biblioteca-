package edu.uio.biblioteca.comun;

import java.util.Map;

/**
 * Duplicado o regla de negocio violada (409): ISBN repetido, sin ejemplares, libro con préstamos...
 * Si el conflicto es de un campo concreto, se indica para mostrarlo junto a él.
 */
public class ConflictoException extends RuntimeException {

    private final String campo;

    public ConflictoException(String mensaje) {
        this(null, mensaje);
    }

    public ConflictoException(String campo, String mensaje) {
        super(mensaje);
        this.campo = campo;
    }

    public Map<String, String> getErrores() {
        return campo == null ? Map.of() : Map.of(campo, getMessage());
    }
}
