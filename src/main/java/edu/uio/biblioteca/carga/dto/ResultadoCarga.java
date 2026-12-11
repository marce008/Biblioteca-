package edu.uio.biblioteca.carga.dto;

import java.util.List;
import java.util.Map;

/**
 * Respuesta de un lote: el resultado de cada fila y cuánto tardó el servidor en guardarlo
 * (validar + insertar en PostgreSQL), medido con System.nanoTime().
 */
public record ResultadoCarga(
        int recibidas,
        int correctas,
        int errores,
        double tiempoServidorMs,
        List<Fila> resultados) {

    /** correcto = true → id del registro creado; false → mensaje y errores por campo. */
    public record Fila(int fila, boolean correcto, Long id, String mensaje, Map<String, String> errores) {

        public static Fila ok(int fila, Long id) {
            return new Fila(fila, true, id, null, Map.of());
        }

        public static Fila error(int fila, String mensaje, Map<String, String> errores) {
            return new Fila(fila, false, null, mensaje, errores);
        }
    }

    public static ResultadoCarga de(List<Fila> resultados, long inicioNanos) {
        int correctas = (int) resultados.stream().filter(Fila::correcto).count();
        double ms = Math.round((System.nanoTime() - inicioNanos) / 10_000.0) / 100.0;
        return new ResultadoCarga(resultados.size(), correctas, resultados.size() - correctas, ms, resultados);
    }
}
