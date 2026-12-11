package edu.uio.biblioteca.validacion;

/**
 * Cédula de ciudadanía de Ecuador (algoritmo módulo 10):
 * 10 dígitos, provincia 01-24, tercer dígito menor que 6 y dígito verificador correcto.
 */
public final class CedulaValidator {

    private CedulaValidator() {
    }

    /** Devuelve null si es válida, o el motivo por el que no lo es. */
    public static String motivoInvalida(String cedula) {
        if (cedula == null || cedula.isBlank()) {
            return "La cédula es obligatoria.";
        }
        String c = cedula.trim();
        if (!c.matches("\\d{10}")) {
            return "La cédula debe tener exactamente 10 dígitos.";
        }
        int provincia = Integer.parseInt(c.substring(0, 2));
        if (provincia < 1 || provincia > 24) {
            return "Los dos primeros dígitos deben ser una provincia (01 a 24).";
        }
        if (c.charAt(2) - '0' >= 6) {
            return "El tercer dígito de una cédula debe ser menor que 6.";
        }
        int suma = 0;
        for (int i = 0; i < 9; i++) {
            int d = c.charAt(i) - '0';
            if (i % 2 == 0) {
                d *= 2;
                if (d > 9) {
                    d -= 9;
                }
            }
            suma += d;
        }
        int verificador = (10 - suma % 10) % 10;
        return verificador == c.charAt(9) - '0' ? null : "La cédula no es válida (dígito verificador incorrecto).";
    }

    public static boolean esValida(String cedula) {
        return motivoInvalida(cedula) == null;
    }
}
