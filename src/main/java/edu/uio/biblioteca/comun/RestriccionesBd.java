package edu.uio.biblioteca.comun;

import java.sql.SQLException;
import java.util.Map;

/**
 * Tercera barrera de validación: traduce una violación de UNIQUE, CHECK o FK de PostgreSQL
 * a un error que el cliente entiende (409 en REST, rechazo en la respuesta SOAP).
 * Normalmente el Service ya lo detecta antes; esto cubre lo que se cuela (por ejemplo,
 * dos peticiones simultáneas con el mismo ISBN).
 */
public final class RestriccionesBd {

    private static final String UNICO = "23505";
    private static final String CLAVE_FORANEA = "23503";
    private static final String CHECK = "23514";

    /** Nombre de la restricción en bd.sql → campo y mensaje para el usuario. */
    private static final Map<String, String[]> MENSAJES = Map.ofEntries(
            Map.entry("uq_libro_isbn", new String[]{"isbn", "Ya existe un libro con ese ISBN."}),
            Map.entry("ck_libro_isbn", new String[]{"isbn", "El ISBN debe tener 13 dígitos y empezar por 978 o 979."}),
            Map.entry("ck_libro_anio", new String[]{"anioPublicacion", "El año debe estar entre 1450 y 2100."}),
            Map.entry("ck_libro_genero", new String[]{"genero", "El género no está en el catálogo."}),
            Map.entry("ck_libro_precio", new String[]{"precioReposicion", "El precio no puede ser negativo."}),
            Map.entry("ck_libro_total", new String[]{"ejemplaresTotal", "Los ejemplares deben estar entre 0 y 1000."}),
            Map.entry("ck_libro_disponible", new String[]{"ejemplaresTotal", "No hay ejemplares disponibles suficientes."}),
            Map.entry("uq_autor_nombre", new String[]{"nombre", "Ya existe un autor con ese nombre."}),
            Map.entry("uq_lector_cedula", new String[]{"cedula", "Ya existe un lector con esa cédula."}),
            Map.entry("uq_lector_correo", new String[]{"correo", "Ya existe un lector con ese correo."}),
            Map.entry("ck_prestamo_plazo", new String[]{"fechaDevolucionPrevista", "El plazo debe ser de 1 a 30 días."}),
            Map.entry("uq_detalle_libro", new String[]{"detalles", "Un libro no puede repetirse en el mismo préstamo."}),
            Map.entry("uq_usuario_username", new String[]{"username", "Ese nombre de usuario ya existe."}),
            Map.entry("uq_usuario_cedula", new String[]{"cedula", "Ya existe un usuario con esa cédula."}),
            Map.entry("ck_usuario_cedula", new String[]{"cedula", "La cédula debe tener 10 dígitos."}));

    private RestriccionesBd() {
    }

    /** true si la causa es que falta una tabla (42P01) o una columna (42703): bd.sql no se ejecutó o es de otra versión. */
    public static boolean faltaEsquema(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof SQLException s && ("42P01".equals(s.getSQLState()) || "42703".equals(s.getSQLState()))) {
                return true;
            }
        }
        return false;
    }

    /** Devuelve la excepción de negocio equivalente, o null si no es una violación de restricción. */
    public static RuntimeException traducir(SQLException e) {
        String estado = e.getSQLState();
        if (!UNICO.equals(estado) && !CHECK.equals(estado) && !CLAVE_FORANEA.equals(estado)) {
            return null;
        }
        String detalle = e.getMessage() == null ? "" : e.getMessage();
        for (Map.Entry<String, String[]> m : MENSAJES.entrySet()) {
            if (detalle.contains(m.getKey())) {
                return new ConflictoException(m.getValue()[0], m.getValue()[1]);
            }
        }
        if (CLAVE_FORANEA.equals(estado)) {
            return new ConflictoException("El registro está relacionado con otros datos y no se puede modificar así.");
        }
        return new ConflictoException("Los datos no cumplen una regla de la base de datos.");
    }
}
