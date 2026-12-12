package edu.uio.biblioteca.auth.service;

import edu.uio.biblioteca.auth.dto.LoginRequest;
import edu.uio.biblioteca.auth.dto.LoginResponse;

public interface AuthService {

    /** Verifica usuario y contraseña y emite el token. Lanza CredencialesInvalidasException si no coinciden. */
    LoginResponse iniciarSesion(LoginRequest datos);

    /** Crea el administrador inicial si todavía no existe. */
    void asegurarAdministrador(String username, String clave, String cedula);

    /** Cierra la sesión en el servidor: su token deja de aceptarse aunque no haya vencido. */
    void cerrarSesion(String sesionId);
}
