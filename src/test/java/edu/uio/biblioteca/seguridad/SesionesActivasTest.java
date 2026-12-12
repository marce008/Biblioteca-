package edu.uio.biblioteca.seguridad;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class SesionesActivasTest {

    /** Reloj que avanza solo cuando la prueba lo pide. */
    static final class RelojManual extends Clock {
        private long ms = 1_000_000;

        void avanzar(long milisegundos) {
            ms += milisegundos;
        }

        @Override
        public long millis() {
            return ms;
        }

        @Override
        public Instant instant() {
            return Instant.ofEpochMilli(ms);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }

    private final RelojManual reloj = new RelojManual();
    // 20 s de inactividad, sin margen: así se prueba el límite exacto.
    private final SesionesActivas sesiones = new SesionesActivas(20, 0, reloj);

    @Test
    void cadaInicioDeSesionTieneSuPropioIdentificador() {
        assertNotEquals(sesiones.abrir(), sesiones.abrir());
    }

    @Test
    void sigueVigenteHasta20SegundosSinActividad() {
        String id = sesiones.abrir();
        reloj.avanzar(20_000);
        assertEquals(SesionesActivas.Estado.VIGENTE, sesiones.registrarActividad(id));
    }

    @Test
    void secierraPasados20SegundosSinActividadYNoVuelveAAbrirse() {
        String id = sesiones.abrir();
        reloj.avanzar(20_001);
        assertEquals(SesionesActivas.Estado.INACTIVA, sesiones.registrarActividad(id));
        assertEquals(SesionesActivas.Estado.CERRADA, sesiones.registrarActividad(id));
    }

    @Test
    void cadaActividadReiniciaElContador() {
        String id = sesiones.abrir();
        for (int i = 0; i < 5; i++) {
            reloj.avanzar(15_000); // 75 s en total, pero nunca 20 s seguidos sin actividad
            assertEquals(SesionesActivas.Estado.VIGENTE, sesiones.registrarActividad(id));
        }
        reloj.avanzar(20_001);
        assertEquals(SesionesActivas.Estado.INACTIVA, sesiones.registrarActividad(id));
    }

    @Test
    void elCierreDeSesionInvalidaElTokenAlInstante() {
        String id = sesiones.abrir();
        sesiones.cerrar(id);
        assertEquals(SesionesActivas.Estado.CERRADA, sesiones.registrarActividad(id));
    }

    @Test
    void unaSesionDesconocidaNoSeAcepta() {
        assertEquals(SesionesActivas.Estado.CERRADA, sesiones.registrarActividad("inventada"));
        assertEquals(SesionesActivas.Estado.CERRADA, sesiones.registrarActividad(null));
    }

    @Test
    void elMargenDelServidorSeSumaALos20Segundos() {
        SesionesActivas conMargen = new SesionesActivas(20, 10, reloj);
        String id = conMargen.abrir();
        reloj.avanzar(30_000);
        assertEquals(SesionesActivas.Estado.VIGENTE, conMargen.registrarActividad(id));
        reloj.avanzar(30_001);
        assertEquals(SesionesActivas.Estado.INACTIVA, conMargen.registrarActividad(id));
    }

    @Test
    void lasSesionesVencidasSeLimpianAlAbrirOtras() {
        sesiones.abrir();
        sesiones.abrir();
        reloj.avanzar(25_000);
        sesiones.abrir();
        assertEquals(1, sesiones.abiertas());
    }
}
