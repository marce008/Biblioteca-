package edu.uio.biblioteca.validacion;

/**
 * Reglas del ISBN-13: 13 dígitos, prefijo 978 o 979 y dígito de control correcto
 * (los 12 primeros dígitos se multiplican alternando por 1 y 3).
 */
public final class IsbnUtil {

    private IsbnUtil() {
    }

    /** Quita guiones y espacios: "978-0-307-47472-8" → "9780307474728". */
    public static String normalizar(String isbn) {
        return isbn == null ? "" : isbn.replaceAll("[\\s-]", "");
    }

    /** Devuelve null si el ISBN es válido, o el motivo. Acepta guiones y espacios. */
    public static String motivoInvalido(String isbn) {
        String limpio = normalizar(isbn);
        if (limpio.isEmpty()) {
            return "El ISBN es obligatorio.";
        }
        if (!limpio.matches("\\d{13}")) {
            return "El ISBN debe tener 13 dígitos.";
        }
        if (!limpio.startsWith("978") && !limpio.startsWith("979")) {
            return "El ISBN debe empezar por 978 o 979.";
        }
        int suma = 0;
        for (int i = 0; i < 12; i++) {
            suma += (limpio.charAt(i) - '0') * (i % 2 == 0 ? 1 : 3);
        }
        int control = (10 - suma % 10) % 10;
        return control == limpio.charAt(12) - '0' ? null : "El ISBN no es válido (dígito de control incorrecto).";
    }
}
