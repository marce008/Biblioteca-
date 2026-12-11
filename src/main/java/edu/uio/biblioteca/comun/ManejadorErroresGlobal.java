package edu.uio.biblioteca.comun;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Manejador global: cualquier excepción de los controladores REST termina aquí
 * y sale como {@link ApiError} con el código HTTP que corresponde.
 */
@RestControllerAdvice
public class ManejadorErroresGlobal {

    private static final Logger log = LoggerFactory.getLogger(ManejadorErroresGlobal.class);

    /** 400: Bean Validation (@Valid) falló en el DTO. Un mensaje por campo. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> datosInvalidos(MethodArgumentNotValidException e, HttpServletRequest req) {
        Map<String, String> errores = new LinkedHashMap<>();
        for (FieldError fe : e.getBindingResult().getFieldErrors()) {
            errores.putIfAbsent(fe.getField(), fe.getDefaultMessage());
        }
        e.getBindingResult().getGlobalErrors()
                .forEach(ge -> errores.putIfAbsent(ge.getObjectName(), ge.getDefaultMessage()));
        return responder(HttpStatus.BAD_REQUEST, "Revisa los datos marcados.", req, errores);
    }

    /** 400: una regla de negocio del Service rechazó un campo. */
    @ExceptionHandler(ValidacionException.class)
    public ResponseEntity<ApiError> reglaInvalida(ValidacionException e, HttpServletRequest req) {
        return responder(HttpStatus.BAD_REQUEST, e.getMessage(), req, e.getErrores());
    }

    /** 400: JSON mal formado o un campo con un tipo que no corresponde (letras en un número). */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> jsonIlegible(HttpMessageNotReadableException e, HttpServletRequest req) {
        return responder(HttpStatus.BAD_REQUEST,
                "El cuerpo no es un JSON válido o algún campo tiene un tipo incorrecto.", req, null);
    }

    /** 400: un parámetro de la URL no tiene el tipo esperado (/libros/abc). */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> parametroInvalido(MethodArgumentTypeMismatchException e, HttpServletRequest req) {
        return responder(HttpStatus.BAD_REQUEST,
                "El parámetro '" + e.getName() + "' no es válido.", req, Map.of(e.getName(), "Valor no válido."));
    }

    /** 403: autenticado, pero sin permiso (por ejemplo, un bibliotecario que intenta registrar usuarios). */
    @ExceptionHandler(AccesoDenegadoException.class)
    public ResponseEntity<ApiError> accesoDenegado(AccesoDenegadoException e, HttpServletRequest req) {
        return responder(HttpStatus.FORBIDDEN, e.getMessage(), req, null);
    }

    /** 404: el registro no existe. */
    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ResponseEntity<ApiError> noEncontrado(RecursoNoEncontradoException e, HttpServletRequest req) {
        return responder(HttpStatus.NOT_FOUND, e.getMessage(), req, null);
    }

    /** 404: la ruta no existe. */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiError> rutaInexistente(NoResourceFoundException e, HttpServletRequest req) {
        return responder(HttpStatus.NOT_FOUND, "La ruta no existe.", req, null);
    }

    /** 405: verbo HTTP no permitido en esa ruta. */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiError> metodoNoPermitido(HttpRequestMethodNotSupportedException e, HttpServletRequest req) {
        return responder(HttpStatus.METHOD_NOT_ALLOWED, "Método " + e.getMethod() + " no permitido aquí.", req, null);
    }

    /** 409: duplicado o regla violada (también lo que llega de UNIQUE/CHECK de la base). */
    @ExceptionHandler(ConflictoException.class)
    public ResponseEntity<ApiError> conflicto(ConflictoException e, HttpServletRequest req) {
        return responder(HttpStatus.CONFLICT, e.getMessage(), req, e.getErrores());
    }

    /** 500: falla al hablar con la base. El detalle técnico solo va al log. */
    @ExceptionHandler(AccesoDatosException.class)
    public ResponseEntity<ApiError> baseDeDatos(AccesoDatosException e, HttpServletRequest req) {
        log.error("Error de base de datos en {}", req.getRequestURI(), e);
        if (RestriccionesBd.faltaEsquema(e)) {
            return responder(HttpStatus.SERVICE_UNAVAILABLE,
                    "La base de datos no tiene las tablas del sistema (o están desactualizadas). Ejecuta bd.sql y reinicia el backend.",
                    req, null);
        }
        return responder(HttpStatus.INTERNAL_SERVER_ERROR, "No se pudo completar la operación en la base de datos.", req, null);
    }

    /** 500: cualquier otra cosa inesperada. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> inesperado(Exception e, HttpServletRequest req) {
        log.error("Error inesperado en {}", req.getRequestURI(), e);
        return responder(HttpStatus.INTERNAL_SERVER_ERROR, "Ocurrió un error inesperado.", req, null);
    }

    private ResponseEntity<ApiError> responder(HttpStatus estado, String mensaje, HttpServletRequest req,
                                               Map<String, String> errores) {
        return ResponseEntity.status(estado)
                .body(ApiError.de(estado.value(), estado.getReasonPhrase(), mensaje, req.getRequestURI(), errores));
    }
}
