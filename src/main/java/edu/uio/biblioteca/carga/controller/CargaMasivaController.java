package edu.uio.biblioteca.carga.controller;

import edu.uio.biblioteca.carga.dto.FilaAutor;
import edu.uio.biblioteca.carga.dto.FilaLector;
import edu.uio.biblioteca.carga.dto.FilaLibro;
import edu.uio.biblioteca.carga.dto.FilaPrestamo;
import edu.uio.biblioteca.carga.dto.FilaUsuario;
import edu.uio.biblioteca.carga.dto.ResultadoCarga;
import edu.uio.biblioteca.carga.service.CargaMasivaService;
import edu.uio.biblioteca.seguridad.UsuarioAutenticado;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Carga masiva por CSV desde el front principal: un endpoint por cada tabla de la base.
 * El front lee el archivo y lo envía por lotes; cada lote responde 200 con el resultado de cada fila y el tiempo
 * del servidor (400 si el lote está vacío o pasa de 500 filas; 403 en usuarios si no eres administrador).
 */
@RestController
@RequestMapping("/api/v1/carga")
public class CargaMasivaController {

    private final CargaMasivaService service;

    public CargaMasivaController(CargaMasivaService service) {
        this.service = service;
    }

    /** Tabla autor. */
    @PostMapping("/autores")
    public ResultadoCarga autores(@RequestBody List<FilaAutor> filas) {
        return service.cargarAutores(filas);
    }

    /** Tabla libro (el autor se busca o se crea por nombre). */
    @PostMapping("/libros")
    public ResultadoCarga libros(@RequestBody List<FilaLibro> filas) {
        return service.cargarLibros(filas);
    }

    /** Tabla lector. */
    @PostMapping("/lectores")
    public ResultadoCarga lectores(@RequestBody List<FilaLector> filas) {
        return service.cargarLectores(filas);
    }

    /** Tablas prestamo + prestamo_detalle (filas con el mismo código = un préstamo, en una transacción). */
    @PostMapping("/prestamos")
    public ResultadoCarga prestamos(@RequestBody List<FilaPrestamo> filas) {
        return service.cargarPrestamos(filas);
    }

    /** Tabla usuario (solo ADMIN). */
    @PostMapping("/usuarios")
    public ResultadoCarga usuarios(@RequestBody List<FilaUsuario> filas,
                                   @RequestAttribute(UsuarioAutenticado.ATRIBUTO) UsuarioAutenticado quien) {
        return service.cargarUsuarios(filas, quien);
    }
}
