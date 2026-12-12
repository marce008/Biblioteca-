package edu.uio.biblioteca.seguridad;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sesiones abiertas en el servidor: cada JWT lleva un identificador de sesión ({@code jti}) y aquí se guarda la
 * última actividad de cada una. Así el cierre de sesión invalida el token de verdad (no basta con borrarlo
 * del navegador) y una sesión sin actividad deja de aceptarse.
 *
 * <p>El front cierra la sesión a los {@code inactividad} segundos exactos sin interacción. El servidor aplica el
 * mismo límite más un pequeño {@code margen} (latencia de red y el aviso de actividad, que el front envía como
 * máximo cada 5 segundos), y rechaza cualquier token cuya sesión se cerró o venció, aunque su firma sea válida.
 *
 * <p>Se guarda en memoria: si el backend se reinicia, todos deben volver a iniciar sesión.
 */
@Component
public class SesionesActivas {

    public enum Estado { VIGENTE, INACTIVA, CERRADA }

    private final Map<String, Long> ultimaActividad = new ConcurrentHashMap<>();
    private final int inactividadSegundos;
    private final long limiteMs;
    private final Clock reloj;

    @Autowired
    public SesionesActivas(@Value("${biblioteca.sesion.inactividad-segundos:20}") int inactividadSegundos,
                           @Value("${biblioteca.sesion.margen-segundos:10}") int margenSegundos) {
        this(inactividadSegundos, margenSegundos, Clock.systemUTC());
    }

    /** Con reloj inyectable para las pruebas. */
    public SesionesActivas(int inactividadSegundos, int margenSegundos, Clock reloj) {
        if (inactividadSegundos < 1 || margenSegundos < 0) {
            throw new IllegalStateException("Revisa biblioteca.sesion.inactividad-segundos y margen-segundos.");
        }
        this.inactividadSegundos = inactividadSegundos;
        this.limiteMs = (inactividadSegundos + margenSegundos) * 1000L;
        this.reloj = reloj;
    }

    /** Abre una sesión nueva y devuelve su identificador (va en el JWT como "jti"). */
    public String abrir() {
        purgarVencidas();
        String id = UUID.randomUUID().toString();
        ultimaActividad.put(id, reloj.millis());
        return id;
    }

    /**
     * Registra actividad de la sesión si sigue vigente. Si pasó el límite sin actividad la cierra.
     * Una sesión cerrada (logout, inactividad o reinicio del servidor) nunca vuelve a abrirse.
     */
    public Estado registrarActividad(String id) {
        if (id == null) {
            return Estado.CERRADA;
        }
        long ahora = reloj.millis();
        Long ultima = ultimaActividad.get(id);
        if (ultima == null) {
            return Estado.CERRADA;
        }
        if (ahora - ultima > limiteMs) {
            ultimaActividad.remove(id);
            return Estado.INACTIVA;
        }
        // computeIfPresent: si otra petición la cerró en el medio (logout), no se vuelve a crear.
        return ultimaActividad.computeIfPresent(id, (k, v) -> Math.max(v, ahora)) != null ? Estado.VIGENTE : Estado.CERRADA;
    }

    /** Cierra la sesión: su token deja de valer aunque todavía no haya vencido. */
    public void cerrar(String id) {
        if (id != null) {
            ultimaActividad.remove(id);
        }
    }

    public int inactividadSegundos() {
        return inactividadSegundos;
    }

    int abiertas() {
        return ultimaActividad.size();
    }

    private void purgarVencidas() {
        long ahora = reloj.millis();
        ultimaActividad.values().removeIf(ultima -> ahora - ultima > limiteMs);
    }
}
