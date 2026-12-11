package edu.uio.biblioteca.libro;

import edu.uio.biblioteca.autor.dto.AutorResponse;
import edu.uio.biblioteca.autor.model.Autor;
import edu.uio.biblioteca.autor.repository.AutorRepository;
import edu.uio.biblioteca.comun.ConflictoException;
import edu.uio.biblioteca.comun.RecursoNoEncontradoException;
import edu.uio.biblioteca.comun.ValidacionException;
import edu.uio.biblioteca.libro.dto.LibroRequest;
import edu.uio.biblioteca.libro.dto.LibroResponse;
import edu.uio.biblioteca.libro.model.Libro;
import edu.uio.biblioteca.libro.repository.LibroRepository;
import edu.uio.biblioteca.libro.service.LibroServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.Year;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Reglas de negocio del Service con repositorios en memoria (sin base de datos). */
class LibroServiceImplTest {

    private LibrosEnMemoria libros;
    private LibroServiceImpl service;

    @BeforeEach
    void preparar() {
        libros = new LibrosEnMemoria();
        service = new LibroServiceImpl(libros, new AutoresEnMemoria());
    }

    private static LibroRequest libro(String isbn, int ejemplares) {
        return new LibroRequest(isbn, "Título de prueba", 1L, 2000, "NOVELA", new BigDecimal("10.5"), ejemplares);
    }

    @Test
    void crearNormalizaIsbnYDejaTodosLosEjemplaresDisponibles() {
        LibroResponse creado = service.crear(libro("978-0-307-47472-8", 4), Libro.Origen.BIBLIOTECA);
        assertEquals("9780307474728", creado.isbn());
        assertEquals(4, creado.ejemplaresDisponibles());
        assertEquals(new BigDecimal("10.50"), creado.precioReposicion());
    }

    @Test
    void isbnRepetidoEsConflictoEnElCampoIsbn() {
        service.crear(libro("9780307474728", 1), Libro.Origen.BIBLIOTECA);
        ConflictoException e = assertThrows(ConflictoException.class,
                () -> service.crear(libro("9780307474728", 1), Libro.Origen.RED_NACIONAL));
        assertEquals(Set.of("isbn"), e.getErrores().keySet());
    }

    @Test
    void autorInexistenteEsErrorDeValidacion() {
        LibroRequest datos = new LibroRequest("9780307474728", "Título", 99L, 2000, "NOVELA", BigDecimal.ONE, 1);
        ValidacionException e = assertThrows(ValidacionException.class, () -> service.crear(datos, Libro.Origen.BIBLIOTECA));
        assertEquals(Set.of("autorId"), e.getErrores().keySet());
    }

    @Test
    void anioFuturoNoSeAcepta() {
        int futuro = Year.now().getValue() + 1;
        LibroRequest datos = new LibroRequest("9780307474728", "Título", 1L, futuro, "NOVELA", BigDecimal.ONE, 1);
        assertThrows(ValidacionException.class, () -> service.crear(datos, Libro.Origen.BIBLIOTECA));
    }

    @Test
    void actualizarConservaLosEjemplaresPrestados() {
        LibroResponse creado = service.crear(libro("9780307474728", 5), Libro.Origen.BIBLIOTECA);
        libros.prestar(creado.id(), 2); // 5 total, 3 disponibles
        LibroResponse editado = service.actualizar(creado.id(), libro("9780307474728", 8));
        assertEquals(6, editado.ejemplaresDisponibles());
        ConflictoException e = assertThrows(ConflictoException.class,
                () -> service.actualizar(creado.id(), libro("9780307474728", 1)));
        assertEquals(Set.of("ejemplaresTotal"), e.getErrores().keySet());
    }

    @Test
    void noSeEliminaUnLibroConPrestamos() {
        LibroResponse creado = service.crear(libro("9780307474728", 1), Libro.Origen.BIBLIOTECA);
        libros.conPrestamos.add(creado.id());
        assertThrows(ConflictoException.class, () -> service.eliminar(creado.id()));
        assertThrows(RecursoNoEncontradoException.class, () -> service.eliminar(999));
    }

    @Test
    void consultarPorIsbnValidaFormatoYExistencia() {
        assertThrows(ValidacionException.class, () -> service.buscarPorIsbn("123"));
        assertThrows(RecursoNoEncontradoException.class, () -> service.buscarPorIsbn("9780307474728"));
    }

    @Test
    void tamanoDePaginaFueraDeRango() {
        assertThrows(ValidacionException.class, () -> service.listar(null, null, 0, 0));
        assertThrows(ValidacionException.class, () -> service.listar(null, null, 0, 101));
    }

    // ------------------------------------------------------------- dobles de prueba

    static class AutoresEnMemoria implements AutorRepository {
        private final Map<Long, Autor> datos = Map.of(1L, new Autor(1L, "Gabriel García Márquez", "Colombiana"));

        @Override
        public List<AutorResponse> listarConTotales() {
            return List.of();
        }

        @Override
        public Optional<Autor> buscarPorId(long id) {
            return Optional.ofNullable(datos.get(id));
        }

        @Override
        public Optional<Autor> buscarPorNombre(String nombre) {
            return datos.values().stream().filter(a -> a.nombre().equalsIgnoreCase(nombre)).findFirst();
        }

        @Override
        public Autor guardar(Autor autor) {
            throw new UnsupportedOperationException();
        }
    }

    static class LibrosEnMemoria implements LibroRepository {
        private final Map<Long, Libro> datos = new TreeMap<>();
        final Set<Long> conPrestamos = new HashSet<>();
        private long siguiente = 1;

        void prestar(long id, int cantidad) {
            Libro l = datos.get(id);
            datos.put(id, new Libro(l.id(), l.isbn(), l.titulo(), l.autorId(), l.autorNombre(), l.anioPublicacion(),
                    l.genero(), l.precioReposicion(), l.ejemplaresTotal(), l.ejemplaresDisponibles() - cantidad,
                    l.origen(), l.creadoEn()));
        }

        @Override
        public List<Libro> buscar(String texto, String genero, int desde, int cantidad) {
            return new ArrayList<>(datos.values()).stream().skip(desde).limit(cantidad).toList();
        }

        @Override
        public long contar(String texto, String genero) {
            return datos.size();
        }

        @Override
        public Optional<Libro> buscarPorId(long id) {
            return Optional.ofNullable(datos.get(id));
        }

        @Override
        public Optional<Libro> buscarPorIsbn(String isbn) {
            return datos.values().stream().filter(l -> l.isbn().equals(isbn)).findFirst();
        }

        @Override
        public boolean existeIsbn(String isbn, Long excluirId) {
            return datos.values().stream().anyMatch(l -> l.isbn().equals(isbn) && !Objects.equals(l.id(), excluirId));
        }

        @Override
        public Libro insertar(Libro l) {
            long id = siguiente++;
            Libro guardado = new Libro(id, l.isbn(), l.titulo(), l.autorId(), "Autor", l.anioPublicacion(), l.genero(),
                    l.precioReposicion(), l.ejemplaresTotal(), l.ejemplaresDisponibles(), l.origen(), LocalDateTime.now());
            datos.put(id, guardado);
            return guardado;
        }

        @Override
        public void actualizar(Libro l) {
            datos.put(l.id(), l);
        }

        @Override
        public boolean eliminar(long id) {
            return datos.remove(id) != null;
        }

        @Override
        public boolean tienePrestamos(long id) {
            return conPrestamos.contains(id);
        }
    }
}
