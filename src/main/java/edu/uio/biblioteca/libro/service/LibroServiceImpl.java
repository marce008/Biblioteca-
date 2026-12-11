package edu.uio.biblioteca.libro.service;

import edu.uio.biblioteca.autor.repository.AutorRepository;
import edu.uio.biblioteca.comun.ConflictoException;
import edu.uio.biblioteca.comun.Pagina;
import edu.uio.biblioteca.comun.RecursoNoEncontradoException;
import edu.uio.biblioteca.comun.ValidacionException;
import edu.uio.biblioteca.libro.dto.LibroRequest;
import edu.uio.biblioteca.libro.dto.LibroResponse;
import edu.uio.biblioteca.libro.model.Libro;
import edu.uio.biblioteca.libro.repository.LibroRepository;
import edu.uio.biblioteca.validacion.IsbnUtil;
import org.springframework.stereotype.Service;

import java.math.RoundingMode;
import java.time.Year;
import java.util.Locale;

@Service
public class LibroServiceImpl implements LibroService {

    private static final int TAMANO_MAXIMO = 100;

    private final LibroRepository libros;
    private final AutorRepository autores;

    public LibroServiceImpl(LibroRepository libros, AutorRepository autores) {
        this.libros = libros;
        this.autores = autores;
    }

    @Override
    public Pagina<LibroResponse> listar(String texto, String genero, int pagina, int tamano) {
        if (pagina < 0) {
            throw new ValidacionException("pagina", "La página no puede ser negativa.");
        }
        if (tamano < 1 || tamano > TAMANO_MAXIMO) {
            throw new ValidacionException("tamano", "El tamaño de página debe estar entre 1 y " + TAMANO_MAXIMO + ".");
        }
        String t = texto == null || texto.isBlank() ? null : texto.trim();
        String g = genero == null || genero.isBlank() ? null : genero.trim().toUpperCase(Locale.ROOT);
        var contenido = libros.buscar(t, g, pagina * tamano, tamano).stream().map(LibroResponse::de).toList();
        return new Pagina<>(contenido, libros.contar(t, g));
    }

    @Override
    public LibroResponse buscarPorId(long id) {
        return LibroResponse.de(obtener(id));
    }

    @Override
    public LibroResponse buscarPorIsbn(String isbn) {
        String limpio = IsbnUtil.normalizar(isbn);
        String motivo = IsbnUtil.motivoInvalido(limpio);
        if (motivo != null) {
            throw new ValidacionException("isbn", motivo);
        }
        return libros.buscarPorIsbn(limpio).map(LibroResponse::de)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe un libro con ISBN " + limpio + "."));
    }

    @Override
    public LibroResponse crear(LibroRequest datos, Libro.Origen origen) {
        String isbn = IsbnUtil.normalizar(datos.isbn());
        validarReglas(datos);
        if (libros.existeIsbn(isbn, null)) {
            throw new ConflictoException("isbn", "Ya existe un libro con ese ISBN.");
        }
        // Un libro nuevo tiene todos sus ejemplares disponibles.
        Libro nuevo = new Libro(null, isbn, datos.titulo().trim(), datos.autorId(), null, datos.anioPublicacion(),
                datos.genero(), datos.precioReposicion().setScale(2, RoundingMode.HALF_UP),
                datos.ejemplaresTotal(), datos.ejemplaresTotal(), origen, null);
        return LibroResponse.de(libros.insertar(nuevo));
    }

    @Override
    public LibroResponse actualizar(long id, LibroRequest datos) {
        Libro actual = obtener(id);
        String isbn = IsbnUtil.normalizar(datos.isbn());
        validarReglas(datos);
        if (libros.existeIsbn(isbn, id)) {
            throw new ConflictoException("isbn", "Ya existe otro libro con ese ISBN.");
        }
        // Los ejemplares prestados no cambian: si el total sube o baja, los disponibles se mueven igual.
        int prestados = actual.ejemplaresTotal() - actual.ejemplaresDisponibles();
        if (datos.ejemplaresTotal() < prestados) {
            throw new ConflictoException("ejemplaresTotal",
                    "Hay " + prestados + " ejemplares prestados: el total no puede ser menor.");
        }
        Libro editado = new Libro(id, isbn, datos.titulo().trim(), datos.autorId(), null, datos.anioPublicacion(),
                datos.genero(), datos.precioReposicion().setScale(2, RoundingMode.HALF_UP),
                datos.ejemplaresTotal(), datos.ejemplaresTotal() - prestados, actual.origen(), actual.creadoEn());
        libros.actualizar(editado);
        return LibroResponse.de(obtener(id));
    }

    @Override
    public void eliminar(long id) {
        obtener(id);
        if (libros.tienePrestamos(id)) {
            throw new ConflictoException("No se puede eliminar: el libro tiene préstamos registrados.");
        }
        libros.eliminar(id);
    }

    /** Reglas que dependen de otros datos y por eso no caben en una anotación del DTO. */
    private void validarReglas(LibroRequest datos) {
        if (autores.buscarPorId(datos.autorId()).isEmpty()) {
            throw new ValidacionException("autorId", "El autor elegido no existe.");
        }
        int anioActual = Year.now().getValue();
        if (datos.anioPublicacion() > anioActual) {
            throw new ValidacionException("anioPublicacion", "El año no puede ser posterior a " + anioActual + ".");
        }
    }

    private Libro obtener(long id) {
        return libros.buscarPorId(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe un libro con id " + id + "."));
    }
}
