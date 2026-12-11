package edu.uio.biblioteca.auth.service;

import edu.uio.biblioteca.auth.dto.LoginRequest;
import edu.uio.biblioteca.auth.dto.LoginResponse;
import edu.uio.biblioteca.auth.model.Usuario;
import edu.uio.biblioteca.auth.repository.UsuarioRepository;
import edu.uio.biblioteca.seguridad.JwtService;
import edu.uio.biblioteca.seguridad.PasswordHasher;
import edu.uio.biblioteca.seguridad.UsuarioAutenticado;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
public class AuthServiceImpl implements AuthService {

    private final UsuarioRepository usuarios;
    private final PasswordHasher hasher;
    private final JwtService jwt;

    public AuthServiceImpl(UsuarioRepository usuarios, PasswordHasher hasher, JwtService jwt) {
        this.usuarios = usuarios;
        this.hasher = hasher;
        this.jwt = jwt;
    }

    @Override
    public LoginResponse iniciarSesion(LoginRequest datos) {
        String username = datos.username().trim().toLowerCase(Locale.ROOT);
        Usuario u = usuarios.buscarPorUsername(username)
                .filter(Usuario::activo)
                .filter(x -> hasher.coincide(datos.password(), x.passwordHash()))
                .orElseThrow(CredencialesInvalidasException::new);
        JwtService.TokenEmitido token = jwt.emitir(new UsuarioAutenticado(u.id(), u.username(), u.nombre(), u.rol()));
        return new LoginResponse(token.token(), token.expira(), u.username(), u.nombre(), u.rol());
    }

    @Override
    public void asegurarAdministrador(String username, String clave, String cedula) {
        String nombre = username.trim().toLowerCase(Locale.ROOT);
        if (usuarios.buscarPorUsername(nombre).isPresent()) {
            return;
        }
        usuarios.guardar(new Usuario(null, cedula, nombre, "Administrador", hasher.cifrar(clave), Usuario.ADMIN, true, null));
    }
}
