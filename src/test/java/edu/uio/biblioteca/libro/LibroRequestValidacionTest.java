package edu.uio.biblioteca.libro;

import edu.uio.biblioteca.libro.dto.LibroRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Segunda barrera: las anotaciones de Bean Validation del DTO (las mismas para REST y SOAP). */
class LibroRequestValidacionTest {

    private static ValidatorFactory fabrica;
    private static Validator validator;

    @BeforeAll
    static void preparar() {
        fabrica = Validation.buildDefaultValidatorFactory();
        validator = fabrica.getValidator();
    }

    @AfterAll
    static void cerrar() {
        fabrica.close();
    }

    @Test
    void libroCorrectoNoTieneErrores() {
        LibroRequest ok = new LibroRequest("9780307474728", "Cien años de soledad", 1L, 1967, "NOVELA",
                new BigDecimal("18.90"), 5);
        assertTrue(validator.validate(ok).isEmpty());
    }

    @Test
    void cadaCampoInvalidoSeReportaConSuNombre() {
        LibroRequest malo = new LibroRequest("9780307474720", "X", null, 1200, "COMIC", new BigDecimal("-1"), 5000);
        Set<String> campos = validator.validate(malo).stream()
                .map(ConstraintViolation::getPropertyPath).map(Object::toString).collect(Collectors.toSet());
        assertEquals(Set.of("isbn", "titulo", "autorId", "anioPublicacion", "genero", "precioReposicion",
                "ejemplaresTotal"), campos);
    }

    @Test
    void precioConTresDecimalesNoPasa() {
        LibroRequest malo = new LibroRequest("9780307474728", "Título", 1L, 1967, "NOVELA", new BigDecimal("1.999"), 1);
        assertEquals("precioReposicion",
                validator.validate(malo).iterator().next().getPropertyPath().toString());
    }
}
