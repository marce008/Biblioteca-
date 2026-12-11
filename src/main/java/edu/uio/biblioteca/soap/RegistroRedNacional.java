package edu.uio.biblioteca.soap;

import edu.uio.biblioteca.autor.dto.AutorRequest;
import edu.uio.biblioteca.autor.model.Autor;
import edu.uio.biblioteca.autor.service.AutorService;
import edu.uio.biblioteca.comun.AccesoDatosException;
import edu.uio.biblioteca.comun.ConflictoException;
import edu.uio.biblioteca.comun.RecursoNoEncontradoException;
import edu.uio.biblioteca.comun.ValidacionException;
import edu.uio.biblioteca.libro.dto.LibroRequest;
import edu.uio.biblioteca.libro.dto.LibroResponse;
import edu.uio.biblioteca.libro.model.Libro;
import edu.uio.biblioteca.libro.service.LibroService;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Lo que hace la Biblioteca cuando la Red Nacional consulta o registra por SOAP.
 * No tiene reglas propias: convierte el XML al mismo LibroRequest que usa REST, lo valida con el
 * mismo Bean Validation y llama al mismo LibroService. Solo traduce los errores a SOAP Fault.
 */
@Component
public class RegistroRedNacional {

    private static final Logger log = LoggerFactory.getLogger(RegistroRedNacional.class);

    /** Nombre del campo en el DTO → nombre del elemento en el XML del contrato. */
    private static final Map<String, String> CAMPO_XML = Map.of(
            "autorId", "autor",
            "ejemplaresTotal", "ejemplares",
            "nombre", "autor",
            "nacionalidad", "nacionalidadAutor");

    private final LibroService libroService;
    private final AutorService autorService;
    private final Validator validator;

    public RegistroRedNacional(LibroService libroService, AutorService autorService, Validator validator) {
        this.libroService = libroService;
        this.autorService = autorService;
        this.validator = validator;
    }

    /** consultarLibro: busca por ISBN y devuelve los datos reales del libro. */
    public LibroResponse consultar(String isbn) {
        if (isbn == null || isbn.isBlank()) {
            throw new SolicitudSoapInvalidaException("El ISBN es obligatorio.", Map.of("isbn", "El ISBN es obligatorio."));
        }
        try {
            return libroService.buscarPorIsbn(isbn);
        } catch (ValidacionException e) {
            throw new SolicitudSoapInvalidaException(e.getMessage(), e.getErrores());
        } catch (RecursoNoEncontradoException e) {
            throw new SolicitudSoapInvalidaException(e.getMessage(), Map.of("isbn", e.getMessage()));
        }
    }

    /** registrarLibro: crea el libro con origen RED_NACIONAL. Aparece enseguida en el front principal. */
    public LibroResponse registrar(LibroSoap datos) {
        Map<String, String> errores = new LinkedHashMap<>();

        // 1. Tipos: si viene "dos mil" en el año, se informa en ese campo.
        Integer anio = entero(datos.anioPublicacion(), "anioPublicacion", errores);
        BigDecimal precio = decimal(datos.precioReposicion(), "precioReposicion", errores);
        Integer ejemplares = entero(datos.ejemplares(), "ejemplares", errores);

        // 2. Las mismas anotaciones de Bean Validation que REST (AutorRequest y LibroRequest).
        String nacionalidad = vacio(datos.nacionalidadAutor()) ? "Desconocida" : datos.nacionalidadAutor().trim();
        AutorRequest autor = new AutorRequest(recortar(datos.autor()), nacionalidad);
        String genero = vacio(datos.genero()) ? null : datos.genero().trim().toUpperCase(Locale.ROOT);
        // autorId provisional (1): el autor real se resuelve después, solo si todo lo demás es válido.
        LibroRequest provisional = new LibroRequest(recortar(datos.isbn()), recortar(datos.titulo()), 1L, anio, genero,
                precio, ejemplares);
        agregar(errores, validator.validate(autor));
        agregar(errores, validator.validate(provisional));
        if (!errores.isEmpty()) {
            throw invalida(errores);
        }

        // 3. ISBN repetido: se revisa antes de crear el autor para no dejar autores sueltos.
        try {
            libroService.buscarPorIsbn(provisional.isbn());
            throw invalida(Map.of("isbn", "Ya existe un libro con ese ISBN."));
        } catch (RecursoNoEncontradoException noExiste) {
            // Lo esperado: el ISBN está libre.
        }

        // 4. Mismo Service que REST.
        try {
            Autor a = autorService.obtenerOCrear(autor);
            LibroRequest definitivo = new LibroRequest(provisional.isbn(), provisional.titulo(), a.id(), anio, genero,
                    precio, ejemplares);
            return libroService.crear(definitivo, Libro.Origen.RED_NACIONAL);
        } catch (ValidacionException e) {
            throw invalida(e.getErrores());
        } catch (ConflictoException e) {
            throw invalida(e.getErrores().isEmpty() ? Map.of("libro", e.getMessage()) : e.getErrores());
        }
    }

    public record ResultadoFila(int fila, boolean correcto, Long id, String mensaje) {
    }

    public record ResultadoCarga(List<ResultadoFila> resultados, double tiempoServidorMs) {
        public long correctos() {
            return resultados.stream().filter(ResultadoFila::correcto).count();
        }
    }

    /** cargarLibros: registra fila por fila; una fila mala no detiene a las demás. */
    public ResultadoCarga cargar(List<LibroSoap> filas) {
        long inicio = System.nanoTime();
        List<ResultadoFila> resultados = new ArrayList<>(filas.size());
        for (LibroSoap fila : filas) {
            try {
                LibroResponse creado = registrar(fila);
                resultados.add(new ResultadoFila(fila.fila(), true, creado.id(), null));
            } catch (SolicitudSoapInvalidaException e) {
                resultados.add(new ResultadoFila(fila.fila(), false, null, e.getMessage()));
            } catch (AccesoDatosException e) {
                log.error("Carga masiva: no se pudo guardar la fila {}", fila.fila(), e);
                resultados.add(new ResultadoFila(fila.fila(), false, null, "No se pudo guardar en la base de datos."));
            } catch (RuntimeException e) {
                log.error("Carga masiva: error inesperado en la fila {}", fila.fila(), e);
                resultados.add(new ResultadoFila(fila.fila(), false, null, "Error inesperado al guardar la fila."));
            }
        }
        return new ResultadoCarga(resultados, (System.nanoTime() - inicio) / 1_000_000.0);
    }

    private static SolicitudSoapInvalidaException invalida(Map<String, String> errores) {
        Map<String, String> enXml = new LinkedHashMap<>();
        errores.forEach((campo, msg) -> enXml.putIfAbsent(CAMPO_XML.getOrDefault(campo, campo), msg));
        String resumen = enXml.entrySet().stream().map(e -> e.getKey() + ": " + e.getValue())
                .collect(Collectors.joining("; "));
        return new SolicitudSoapInvalidaException("Datos inválidos. " + resumen, enXml);
    }

    private static <T> void agregar(Map<String, String> errores, java.util.Set<ConstraintViolation<T>> violaciones) {
        for (ConstraintViolation<T> v : violaciones) {
            String campo = v.getPropertyPath().toString();
            String enXml = CAMPO_XML.getOrDefault(campo, campo);
            // Si ya hubo un error de tipo en ese campo, se conserva (es más preciso).
            errores.putIfAbsent(enXml, v.getMessage());
        }
    }

    private static Integer entero(String texto, String campo, Map<String, String> errores) {
        if (vacio(texto)) {
            return null; // @NotNull del DTO dará el mensaje de obligatorio.
        }
        try {
            return Integer.valueOf(texto.trim());
        } catch (NumberFormatException e) {
            errores.put(campo, "Debe ser un número entero.");
            return null;
        }
    }

    private static BigDecimal decimal(String texto, String campo, Map<String, String> errores) {
        if (vacio(texto)) {
            return null;
        }
        try {
            return new BigDecimal(texto.trim());
        } catch (NumberFormatException e) {
            errores.put(campo, "Debe ser un número con punto decimal, por ejemplo 15.50.");
            return null;
        }
    }

    private static boolean vacio(String s) {
        return s == null || s.isBlank();
    }

    private static String recortar(String s) {
        return s == null ? null : s.trim();
    }
}
