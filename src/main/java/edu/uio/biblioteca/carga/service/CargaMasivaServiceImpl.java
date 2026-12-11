package edu.uio.biblioteca.carga.service;

import edu.uio.biblioteca.autor.dto.AutorRequest;
import edu.uio.biblioteca.autor.model.Autor;
import edu.uio.biblioteca.autor.service.AutorService;
import edu.uio.biblioteca.auth.dto.UsuarioRequest;
import edu.uio.biblioteca.auth.model.Usuario;
import edu.uio.biblioteca.auth.service.UsuarioService;
import edu.uio.biblioteca.carga.dto.FilaAutor;
import edu.uio.biblioteca.carga.dto.FilaLector;
import edu.uio.biblioteca.carga.dto.FilaLibro;
import edu.uio.biblioteca.carga.dto.FilaPrestamo;
import edu.uio.biblioteca.carga.dto.FilaUsuario;
import edu.uio.biblioteca.carga.dto.ResultadoCarga;
import edu.uio.biblioteca.comun.AccesoDatosException;
import edu.uio.biblioteca.comun.AccesoDenegadoException;
import edu.uio.biblioteca.comun.ConflictoException;
import edu.uio.biblioteca.comun.RecursoNoEncontradoException;
import edu.uio.biblioteca.comun.ValidacionException;
import edu.uio.biblioteca.lector.dto.LectorRequest;
import edu.uio.biblioteca.lector.dto.LectorResponse;
import edu.uio.biblioteca.lector.service.LectorService;
import edu.uio.biblioteca.libro.dto.LibroRequest;
import edu.uio.biblioteca.libro.model.Libro;
import edu.uio.biblioteca.libro.service.LibroService;
import edu.uio.biblioteca.prestamo.dto.PrestamoRequest;
import edu.uio.biblioteca.prestamo.service.PrestamoService;
import edu.uio.biblioteca.seguridad.UsuarioAutenticado;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * No tiene reglas propias: cada fila se convierte al mismo Request que usa el formulario, se valida con el
 * mismo Bean Validation y se guarda con el mismo Service. Una fila mala no detiene a las demás.
 */
@Service
public class CargaMasivaServiceImpl implements CargaMasivaService {

    private static final Logger log = LoggerFactory.getLogger(CargaMasivaServiceImpl.class);

    /** Nombre del campo en el DTO → nombre de la columna del CSV, para que el mensaje se entienda. */
    private static final Map<String, String> COLUMNA = Map.of(
            "autorId", "autor",
            "ejemplaresTotal", "ejemplares",
            "nombre", "autor",
            "nacionalidad", "nacionalidadAutor");

    private final LibroService libroService;
    private final AutorService autorService;
    private final LectorService lectorService;
    private final PrestamoService prestamoService;
    private final UsuarioService usuarioService;
    private final Validator validator;

    public CargaMasivaServiceImpl(LibroService libroService, AutorService autorService,
                                  LectorService lectorService, PrestamoService prestamoService,
                                  UsuarioService usuarioService, Validator validator) {
        this.prestamoService = prestamoService;
        this.usuarioService = usuarioService;
        this.libroService = libroService;
        this.autorService = autorService;
        this.lectorService = lectorService;
        this.validator = validator;
    }

    @Override
    public ResultadoCarga cargarAutores(List<FilaAutor> filas) {
        return procesar(filas, FilaAutor::fila, this::guardarAutor);
    }

    @Override
    public ResultadoCarga cargarUsuarios(List<FilaUsuario> filas, UsuarioAutenticado quien) {
        // Se revisa una vez para todo el lote: un bibliotecario recibe 403, no 500 filas rechazadas.
        if (quien == null || !Usuario.ADMIN.equals(quien.rol())) {
            throw new AccesoDenegadoException("Solo un administrador puede cargar usuarios.");
        }
        return procesar(filas, FilaUsuario::fila, f -> guardarUsuario(f, quien));
    }

    @Override
    public ResultadoCarga cargarPrestamos(List<FilaPrestamo> filas) {
        validarLote(filas);
        long inicio = System.nanoTime();
        // Filas con el mismo código = un préstamo. LinkedHashMap conserva el orden del archivo.
        Map<String, List<FilaPrestamo>> grupos = new LinkedHashMap<>();
        for (FilaPrestamo f : filas) {
            String codigo = vacio(f.codigo()) ? "línea " + f.fila() : f.codigo().trim();
            grupos.computeIfAbsent(codigo, c -> new ArrayList<>()).add(f);
        }
        List<ResultadoCarga.Fila> resultados = new ArrayList<>(filas.size());
        for (List<FilaPrestamo> grupo : grupos.values()) {
            ResultadoCarga.Fila r = intentar(grupo.get(0).fila(), () -> guardarPrestamo(grupo));
            // El préstamo se guarda o se rechaza completo: todas sus filas llevan el mismo resultado.
            for (FilaPrestamo f : grupo) {
                resultados.add(new ResultadoCarga.Fila(f.fila(), r.correcto(), r.id(), r.mensaje(), r.errores()));
            }
        }
        return ResultadoCarga.de(resultados, inicio);
    }

    @Override
    public ResultadoCarga cargarLibros(List<FilaLibro> filas) {
        return procesar(filas, FilaLibro::fila, this::guardarLibro);
    }

    @Override
    public ResultadoCarga cargarLectores(List<FilaLector> filas) {
        return procesar(filas, FilaLector::fila, this::guardarLector);
    }

    private <T> ResultadoCarga procesar(List<T> filas, Function<T, Integer> numero, Function<T, Long> guardar) {
        validarLote(filas);
        long inicio = System.nanoTime();
        List<ResultadoCarga.Fila> resultados = new ArrayList<>(filas.size());
        for (T fila : filas) {
            resultados.add(intentar(numero.apply(fila), () -> guardar.apply(fila)));
        }
        return ResultadoCarga.de(resultados, inicio);
    }

    private static void validarLote(List<?> filas) {
        if (filas == null || filas.isEmpty()) {
            throw new ValidacionException("filas", "El lote no trae filas.");
        }
        if (filas.size() > MAXIMO_POR_LOTE) {
            throw new ValidacionException("filas", "Máximo " + MAXIMO_POR_LOTE + " filas por lote.");
        }
    }

    /** Ejecuta el guardado de una fila (o grupo) y convierte cualquier error en un resultado de esa fila. */
    private static ResultadoCarga.Fila intentar(int n, Supplier<Long> guardar) {
        try {
            return ResultadoCarga.Fila.ok(n, guardar.get());
        } catch (ValidacionException e) {
            return ResultadoCarga.Fila.error(n, resumen(e.getErrores()), e.getErrores());
        } catch (ConflictoException e) {
            return ResultadoCarga.Fila.error(n, e.getMessage(), e.getErrores());
        } catch (RecursoNoEncontradoException e) {
            return ResultadoCarga.Fila.error(n, e.getMessage(), Map.of());
        } catch (AccesoDatosException e) {
            log.error("Carga CSV: no se pudo guardar la fila {}", n, e);
            return ResultadoCarga.Fila.error(n, "No se pudo guardar en la base de datos.", Map.of());
        } catch (RuntimeException e) {
            log.error("Carga CSV: error inesperado en la fila {}", n, e);
            return ResultadoCarga.Fila.error(n, "Error inesperado al guardar la fila.", Map.of());
        }
    }

    private Long guardarAutor(FilaAutor f) {
        AutorRequest datos = new AutorRequest(recortar(f.nombre()), recortar(f.nacionalidad()));
        Map<String, String> errores = new LinkedHashMap<>();
        agregar(errores, validator.validate(datos), Map.of());
        if (!errores.isEmpty()) {
            throw new ValidacionException(errores);
        }
        return autorService.crear(datos).id(); // 409 si el autor ya existe
    }

    private Long guardarUsuario(FilaUsuario f, UsuarioAutenticado quien) {
        String rol = vacio(f.rol()) ? Usuario.BIBLIOTECARIO : f.rol().trim().toUpperCase(Locale.ROOT);
        UsuarioRequest datos = new UsuarioRequest(recortar(f.cedula()), recortar(f.nombre()), recortar(f.username()),
                f.password() == null ? null : f.password(), rol);
        Map<String, String> errores = new LinkedHashMap<>();
        agregar(errores, validator.validate(datos), Map.of());
        if (!errores.isEmpty()) {
            throw new ValidacionException(errores);
        }
        return usuarioService.registrar(datos, quien).id();
    }

    /** Un préstamo con todas sus filas: resuelve lector (cédula) y libros (ISBN) y llama al mismo PrestamoService. */
    private Long guardarPrestamo(List<FilaPrestamo> grupo) {
        FilaPrestamo primera = grupo.get(0);
        Map<String, String> errores = new LinkedHashMap<>();
        String cedula = recortar(primera.cedulaLector());
        String fechaTxt = recortar(primera.fechaDevolucion());
        for (FilaPrestamo f : grupo) {
            if (!java.util.Objects.equals(cedula, recortar(f.cedulaLector()))
                    || !java.util.Objects.equals(fechaTxt, recortar(f.fechaDevolucion()))) {
                throw new ValidacionException("codigo",
                        "Las filas del préstamo " + primera.codigo() + " deben tener la misma cédula y la misma fecha.");
            }
        }

        // Lector por cédula.
        Long lectorId = null;
        if (vacio(cedula)) {
            errores.put("cedulaLector", "La cédula del lector es obligatoria.");
        } else {
            lectorId = lectorService.listar(cedula).stream()
                    .filter(l -> cedula.equals(l.cedula())).map(LectorResponse::id).findFirst().orElse(null);
            if (lectorId == null) {
                errores.put("cedulaLector", "No hay un lector con la cédula " + cedula + ".");
            }
        }
        LocalDate fecha = fecha(fechaTxt, errores);

        // Libros por ISBN.
        List<PrestamoRequest.Detalle> detalles = new ArrayList<>();
        for (FilaPrestamo f : grupo) {
            Integer cantidad = entero(f.cantidad(), "cantidad", errores);
            if (vacio(f.isbn())) {
                errores.put("isbn", "El ISBN es obligatorio (línea " + f.fila() + ").");
                continue;
            }
            try {
                detalles.add(new PrestamoRequest.Detalle(libroService.buscarPorIsbn(f.isbn().trim()).id(), cantidad));
            } catch (RecursoNoEncontradoException | ValidacionException e) {
                errores.putIfAbsent("isbn", "No hay un libro con el ISBN " + f.isbn().trim() + " (línea " + f.fila() + ").");
            }
        }
        if (!errores.isEmpty()) {
            throw new ValidacionException(errores);
        }

        PrestamoRequest datos = new PrestamoRequest(lectorId, fecha, detalles);
        agregar(errores, validator.validate(datos), Map.of());
        if (!errores.isEmpty()) {
            throw new ValidacionException(enLineas(errores, grupo));
        }
        try {
            // Mismo Service que el formulario: inserta prestamo + prestamo_detalle y descuenta ejemplares
            // en una sola transacción (rollback si un libro no alcanza).
            return prestamoService.registrar(datos).id();
        } catch (ValidacionException e) {
            throw new ValidacionException(enLineas(e.getErrores(), grupo));
        } catch (ConflictoException e) {
            Map<String, String> enLinea = enLineas(e.getErrores(), grupo);
            throw enLinea.isEmpty() ? e : new ConflictoException(enLinea.keySet().iterator().next(), e.getMessage());
        }
    }

    /** "detalles[1].cantidad" → "isbn 978… (línea 5)", para que se sepa qué fila del archivo falló. */
    private static Map<String, String> enLineas(Map<String, String> errores, List<FilaPrestamo> grupo) {
        Map<String, String> salida = new LinkedHashMap<>();
        errores.forEach((campo, msg) -> {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("^detalles\\[(\\d+)]").matcher(campo);
            if (m.find() && Integer.parseInt(m.group(1)) < grupo.size()) {
                FilaPrestamo f = grupo.get(Integer.parseInt(m.group(1)));
                salida.put("isbn " + f.isbn().trim() + " (línea " + f.fila() + ")", msg);
            } else {
                salida.put(campo.equals("lectorId") ? "cedulaLector" : campo.equals("fechaDevolucionPrevista")
                        ? "fechaDevolucion" : campo, msg);
            }
        });
        return salida;
    }

    private static LocalDate fecha(String texto, Map<String, String> errores) {
        if (vacio(texto)) {
            errores.put("fechaDevolucion", "La fecha de devolución es obligatoria.");
            return null;
        }
        for (DateTimeFormatter formato : List.of(DateTimeFormatter.ISO_LOCAL_DATE, DateTimeFormatter.ofPattern("dd/MM/yyyy"))) {
            try {
                return LocalDate.parse(texto.trim(), formato);
            } catch (DateTimeParseException ignorado) {
                // se prueba el siguiente formato
            }
        }
        errores.put("fechaDevolucion", "Usa el formato AAAA-MM-DD (por ejemplo 2027-01-15) o DD/MM/AAAA.");
        return null;
    }

    /** Devuelve el id del libro creado o lanza ValidacionException / ConflictoException. */
    private Long guardarLibro(FilaLibro f) {
        Map<String, String> errores = new LinkedHashMap<>();
        // 1. Tipos: si el año dice "dos mil", el error va en esa columna.
        Integer anio = entero(f.anioPublicacion(), "anioPublicacion", errores);
        BigDecimal precio = decimal(f.precioReposicion(), "precioReposicion", errores);
        Integer ejemplares = entero(f.ejemplares(), "ejemplares", errores);

        // 2. Las mismas anotaciones que el formulario (AutorRequest y LibroRequest).
        String nacionalidad = vacio(f.nacionalidadAutor()) ? "Desconocida" : f.nacionalidadAutor().trim();
        AutorRequest autor = new AutorRequest(recortar(f.autor()), nacionalidad);
        String genero = vacio(f.genero()) ? null : f.genero().trim().toUpperCase(Locale.ROOT);
        // autorId provisional: el autor real se busca o crea solo si todo lo demás es válido.
        LibroRequest provisional = new LibroRequest(recortar(f.isbn()), recortar(f.titulo()), 1L, anio, genero,
                precio, ejemplares);
        agregar(errores, validator.validate(autor), COLUMNA);
        agregar(errores, validator.validate(provisional), COLUMNA);
        if (!errores.isEmpty()) {
            throw new ValidacionException(errores);
        }

        // 3. ISBN repetido: se revisa antes de crear el autor para no dejar autores sueltos.
        try {
            libroService.buscarPorIsbn(provisional.isbn());
            throw new ConflictoException("isbn", "Ya existe un libro con ese ISBN.");
        } catch (RecursoNoEncontradoException libre) {
            // Lo esperado: el ISBN está libre.
        }

        // 4. Mismos Services que el formulario de libros.
        Autor a = autorService.obtenerOCrear(autor);
        LibroRequest definitivo = new LibroRequest(provisional.isbn(), provisional.titulo(), a.id(), anio, genero,
                precio, ejemplares);
        return libroService.crear(definitivo, Libro.Origen.BIBLIOTECA).id();
    }

    private Long guardarLector(FilaLector f) {
        String telefono = f.telefono() == null ? "" : f.telefono().trim();
        LectorRequest datos = new LectorRequest(recortar(f.cedula()), recortar(f.nombre()), recortar(f.apellido()),
                recortar(f.correo()), telefono);
        Map<String, String> errores = new LinkedHashMap<>();
        agregar(errores, validator.validate(datos), Map.of()); // en lectores el campo ya es la columna
        if (!errores.isEmpty()) {
            throw new ValidacionException(errores);
        }
        return lectorService.crear(datos).id();
    }

    private static String resumen(Map<String, String> errores) {
        return errores.entrySet().stream().map(e -> e.getKey() + ": " + e.getValue())
                .collect(Collectors.joining("; "));
    }

    private static <T> void agregar(Map<String, String> errores, Set<ConstraintViolation<T>> violaciones,
                                    Map<String, String> columna) {
        for (ConstraintViolation<T> v : violaciones) {
            String campo = v.getPropertyPath().toString();
            // Si ya hubo un error de tipo en esa columna se conserva: es más preciso.
            errores.putIfAbsent(columna.getOrDefault(campo, campo), v.getMessage());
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
