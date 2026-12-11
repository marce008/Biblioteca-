package edu.uio.biblioteca.validacion;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ValidadoresTest {

    @ParameterizedTest
    @ValueSource(strings = {"1710034065", "0931811087", "1713175071", "0150000214", "1712345675"})
    void cedulasDelSeedSonValidas(String cedula) {
        assertTrue(CedulaValidator.esValida(cedula));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1710034066", "2510034065", "1790034065", "171003406", "17100340AB", ""})
    void cedulasInvalidas(String cedula) {
        assertFalse(CedulaValidator.esValida(cedula));
        assertNotNull(CedulaValidator.motivoInvalida(cedula));
    }

    @ParameterizedTest
    @ValueSource(strings = {"9780307474728", "9789978670019", "978-0-13-468599-1", "978 0141439518"})
    void isbnValidos(String isbn) {
        assertNull(IsbnUtil.motivoInvalido(IsbnUtil.normalizar(isbn)));
    }

    @Test
    void isbnConDigitoDeControlIncorrecto() {
        assertEquals("El ISBN no es válido (dígito de control incorrecto).", IsbnUtil.motivoInvalido("9780307474720"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"123", "9770307474728", "97803074747281", "97803074747AB"})
    void isbnMalFormados(String isbn) {
        assertNotNull(IsbnUtil.motivoInvalido(IsbnUtil.normalizar(isbn)));
    }
}
