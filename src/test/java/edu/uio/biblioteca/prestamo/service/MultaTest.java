package edu.uio.biblioteca.prestamo.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MultaTest {

    private static final LocalDate PREVISTA = LocalDate.of(2026, 3, 10);

    @Test
    void aTiempoNoHayMulta() {
        assertEquals(new BigDecimal("0.00"), PrestamoServiceImpl.calcularMulta(PREVISTA, PREVISTA));
        assertEquals(new BigDecimal("0.00"), PrestamoServiceImpl.calcularMulta(PREVISTA, PREVISTA.minusDays(3)));
    }

    @Test
    void cincuentaCentavosPorDiaDeRetraso() {
        assertEquals(new BigDecimal("0.50"), PrestamoServiceImpl.calcularMulta(PREVISTA, PREVISTA.plusDays(1)));
        assertEquals(new BigDecimal("6.00"), PrestamoServiceImpl.calcularMulta(PREVISTA, PREVISTA.plusDays(12)));
    }
}
