package edu.uio.biblioteca.seguridad;

/** Quién hizo la petición, según el token JWT. El filtro lo deja como atributo de la petición. */
public record UsuarioAutenticado(long id, String username, String nombre, String rol) {

    public static final String ATRIBUTO = "usuarioAutenticado";
}
