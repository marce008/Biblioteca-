package edu.uio.biblioteca.carga.service;

import edu.uio.biblioteca.carga.dto.FilaAutor;
import edu.uio.biblioteca.carga.dto.FilaLector;
import edu.uio.biblioteca.carga.dto.FilaLibro;
import edu.uio.biblioteca.carga.dto.FilaPrestamo;
import edu.uio.biblioteca.carga.dto.FilaUsuario;
import edu.uio.biblioteca.carga.dto.ResultadoCarga;
import edu.uio.biblioteca.seguridad.UsuarioAutenticado;

import java.util.List;

/**
 * Carga masiva desde CSV (front principal, por REST), una operación por cada tabla de la base:
 * autor, libro, lector, prestamo + prestamo_detalle y usuario. Cada fila se guarda o se rechaza por separado.
 */
public interface CargaMasivaService {

    int MAXIMO_POR_LOTE = 500;

    ResultadoCarga cargarAutores(List<FilaAutor> filas);

    ResultadoCarga cargarLibros(List<FilaLibro> filas);

    ResultadoCarga cargarLectores(List<FilaLector> filas);

    /** Agrupa las filas por código; cada grupo es un préstamo con sus detalles (todo o nada). */
    ResultadoCarga cargarPrestamos(List<FilaPrestamo> filas);

    /** Solo ADMIN (403 para los demás, como el formulario de usuarios). */
    ResultadoCarga cargarUsuarios(List<FilaUsuario> filas, UsuarioAutenticado quien);
}
