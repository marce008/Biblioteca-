package edu.uio.biblioteca.carga;

import edu.uio.biblioteca.autor.service.AutorService;
import edu.uio.biblioteca.carga.dto.FilaLector;
import edu.uio.biblioteca.carga.dto.FilaLibro;
import edu.uio.biblioteca.carga.dto.ResultadoCarga;
import edu.uio.biblioteca.carga.service.CargaMasivaServiceImpl;
import edu.uio.biblioteca.comun.ConflictoException;
import edu.uio.biblioteca.comun.ValidacionException;
import edu.uio.biblioteca.lector.dto.LectorResponse;
import edu.uio.biblioteca.lector.service.LectorService;
import edu.uio.biblioteca.libro.service.LibroService;
import edu.uio.biblioteca.prestamo.service.PrestamoService;
import edu.uio.biblioteca.auth.service.UsuarioService;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CargaMasivaServiceImplTest {

    private static ValidatorFactory fabrica;

    @BeforeAll
    static void abrir() {
        fabrica = Validation.buildDefaultValidatorFactory();
    }

    @AfterAll
    static void cerrar() {
        fabrica.close();
    }

    @Test
    void lectoresBuenosYMalosSeInformanPorFilaConSuColumna() {
        LectorService lectores = mock(LectorService.class);
        LectorResponse creado = mock(LectorResponse.class);
        when(creado.id()).thenReturn(10L);
        when(lectores.crear(any()))
                .thenReturn(creado)
                .thenThrow(new ConflictoException("cedula", "Ya existe un lector con esa cédula."));
        var service = new CargaMasivaServiceImpl(mock(LibroService.class), mock(AutorService.class), lectores,
                mock(PrestamoService.class), mock(UsuarioService.class), fabrica.getValidator());

        ResultadoCarga r = service.cargarLectores(List.of(
                new FilaLector(2, "1706543210", "Rosa", "Benítez", "rosa@correo.ec", ""),
                new FilaLector(3, "1713175071", "Lucía", "Repetida", "lucia@correo.ec", ""),
                new FilaLector(4, "2301112229", "J0rge", "Números", "jorge@correo.ec", "")));

        assertEquals(1, r.correctas());
        assertEquals(2, r.errores());
        assertTrue(r.resultados().get(0).correcto());
        assertEquals("Ya existe un lector con esa cédula.", r.resultados().get(1).mensaje());
        // El nombre del lector se informa como "nombre" (no como "autor", que es solo para libros).
        assertTrue(r.resultados().get(2).errores().containsKey("nombre"));
    }

    @Test
    void libroConTextoEnNumerosNoLlegaAlService() {
        LibroService libros = mock(LibroService.class);
        AutorService autores = mock(AutorService.class);
        var service = new CargaMasivaServiceImpl(libros, autores, mock(LectorService.class),
                mock(PrestamoService.class), mock(UsuarioService.class), fabrica.getValidator());

        ResultadoCarga r = service.cargarLibros(List.of(
                new FilaLibro(5, "9788420412146", "Año en letras", "Autor Dos", "Peruana", "dos mil", "ENSAYO", "9.90", "2")));

        assertFalse(r.resultados().get(0).correcto());
        assertEquals("Debe ser un número entero.", r.resultados().get(0).errores().get("anioPublicacion"));
        verifyNoInteractions(libros, autores);
    }

    @Test
    void bibliotecarioNoPuedeCargarUsuarios() {
        var service = new CargaMasivaServiceImpl(mock(LibroService.class), mock(AutorService.class),
                mock(LectorService.class), mock(PrestamoService.class), mock(UsuarioService.class), fabrica.getValidator());
        var bibliotecario = new edu.uio.biblioteca.seguridad.UsuarioAutenticado(2L, "biblio", "Bibliotecario", "BIBLIOTECARIO");
        assertThrows(edu.uio.biblioteca.comun.AccesoDenegadoException.class, () -> service.cargarUsuarios(
                List.of(new edu.uio.biblioteca.carga.dto.FilaUsuario(2, "1706543210", "Rosa Benítez", "rbenitez", "Clave2026", "")),
                bibliotecario));
    }

    @Test
    void lasFilasDeUnPrestamoSeGuardanJuntasYConElMismoResultado() {
        LectorService lectores = mock(LectorService.class);
        LectorResponse lector = mock(LectorResponse.class);
        when(lector.id()).thenReturn(3L);
        when(lector.cedula()).thenReturn("1713175071");
        when(lectores.listar("1713175071")).thenReturn(List.of(lector));
        LibroService libros = mock(LibroService.class);
        var libro = mock(edu.uio.biblioteca.libro.dto.LibroResponse.class);
        when(libro.id()).thenReturn(1L);
        when(libros.buscarPorIsbn(any())).thenReturn(libro);
        PrestamoService prestamos = mock(PrestamoService.class);
        var creado = mock(edu.uio.biblioteca.prestamo.dto.PrestamoResponse.class);
        when(creado.id()).thenReturn(50L);
        when(prestamos.registrar(any())).thenReturn(creado);
        var service = new CargaMasivaServiceImpl(libros, mock(AutorService.class), lectores, prestamos,
                mock(UsuarioService.class), fabrica.getValidator());
        String fecha = java.time.LocalDate.now().plusDays(7).toString();

        ResultadoCarga r = service.cargarPrestamos(List.of(
                new edu.uio.biblioteca.carga.dto.FilaPrestamo(2, "P1", "1713175071", fecha, "9780307474728", "1"),
                new edu.uio.biblioteca.carga.dto.FilaPrestamo(3, "P1", "1713175071", fecha, "9788497592208", "1"),
                new edu.uio.biblioteca.carga.dto.FilaPrestamo(4, "P2", "9999999999", fecha, "9780307474728", "1")));

        assertEquals(3, r.recibidas());
        assertEquals(2, r.correctas());
        assertEquals(50L, r.resultados().get(1).id()); // las dos filas de P1 son el mismo préstamo
        assertTrue(r.resultados().get(2).errores().containsKey("cedulaLector"));
        org.mockito.Mockito.verify(prestamos, org.mockito.Mockito.times(1)).registrar(any());
    }

    @Test
    void loteVacioOMuyGrandeEsInvalido() {
        var service = new CargaMasivaServiceImpl(mock(LibroService.class), mock(AutorService.class),
                mock(LectorService.class), mock(PrestamoService.class), mock(UsuarioService.class), fabrica.getValidator());
        assertThrows(ValidacionException.class, () -> service.cargarLectores(List.of()));
        List<FilaLector> grande = new ArrayList<>(Collections.nCopies(501,
                new FilaLector(1, "1706543210", "Rosa", "Benítez", "rosa@correo.ec", "")));
        assertThrows(ValidacionException.class, () -> service.cargarLectores(grande));
    }
}
