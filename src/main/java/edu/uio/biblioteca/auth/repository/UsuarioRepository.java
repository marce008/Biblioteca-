package edu.uio.biblioteca.auth.repository;

import edu.uio.biblioteca.auth.model.Usuario;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository {

    Optional<Usuario> buscarPorUsername(String username);

    Optional<Usuario> buscarPorId(long id);

    List<Usuario> listar();

    boolean existeUsername(String username);

    boolean existeCedula(String cedula);

    Usuario guardar(Usuario usuario);

    void cambiarActivo(long id, boolean activo);
}
