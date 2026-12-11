package edu.uio.biblioteca.auth.service;

import edu.uio.biblioteca.auth.dto.RegistroRequest;
import edu.uio.biblioteca.auth.dto.UsuarioRequest;
import edu.uio.biblioteca.auth.dto.UsuarioResponse;
import edu.uio.biblioteca.seguridad.UsuarioAutenticado;

import java.util.List;

public interface UsuarioService {

    List<UsuarioResponse> listar(UsuarioAutenticado quien);

    UsuarioResponse registrar(UsuarioRequest datos, UsuarioAutenticado quien);

    /** Registro público desde la pantalla de ingreso: siempre crea un BIBLIOTECARIO activo. */
    UsuarioResponse registrarCuenta(RegistroRequest datos);

    UsuarioResponse cambiarActivo(long id, boolean activo, UsuarioAutenticado quien);
}
