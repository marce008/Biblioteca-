package edu.uio.biblioteca.auth.service;

import edu.uio.biblioteca.auth.dto.LoginRequest;
import edu.uio.biblioteca.auth.dto.LoginResponse;
import edu.uio.biblioteca.auth.model.Usuario;
import edu.uio.biblioteca.auth.repository.UsuarioRepository;
import edu.uio.biblioteca.seguridad.JwtService;
import edu.uio.biblioteca.seguridad.PasswordHasher;
import edu.uio.biblioteca.seguridad.SesionesActivas;
import edu.uio.biblioteca.seguridad.UsuarioAutenticado;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
public class AuthServiceImpl implements AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);

    private final UsuarioRepository usuarios;
    private final PasswordHasher hasher;
    private final JwtService jwt;
    private final SesionesActivas sesiones;

    public AuthServiceImpl(UsuarioRepository usuarios, PasswordHasher hasher, JwtService jwt, SesionesActivas sesiones) {
        this.usuarios = usuarios;
        this.hasher = hasher;
        this.jwt = jwt;
        this.sesiones = sesiones;
    }

    @Override
    public LoginResponse iniciarSesion(LoginRequest datos) {
        String username = datos.username().trim().toLowerCase(Locale.ROOT);
        // BCrypt.matches: toma la sal y el costo del hash guardado y compara en tiempo constante.
        Usuario u = usuarios.buscarPorUsername(username)
                .filter(Usuario::activo)
                .filter(x -> hasher.coincide(datos.password(), x.passwordHash()))
                .orElseThrow(CredencialesInvalidasException::new);
        migrarSiHaceFalta(u, datos.password());
        String sesionId = sesiones.abrir();
        JwtService.TokenEmitido token = jwt.emitir(new UsuarioAutenticado(u.id(), u.username(), u.nombre(), u.rol()), sesionId);
        return new LoginResponse(token.token(), token.expira(), u.username(), u.nombre(), u.rol(),
                sesiones.inactividadSegundos());
    }

    @Override
    public void cerrarSesion(String sesionId) {
        sesiones.cerrar(sesionId);
    }

    @Override
    public void asegurarAdministrador(String username, String clave, String cedula) {
        String nombre = username.trim().toLowerCase(Locale.ROOT);
        if (usuarios.buscarPorUsername(nombre).isPresent()) {
            return;
        }
        usuarios.guardar(new Usuario(null, cedula, nombre, "Administrador", hasher.cifrar(clave), Usuario.ADMIN, true, null));
    }

    /**
     * Cuentas creadas antes con PBKDF2: con la contraseña recién verificada se guarda el hash BCrypt.
     * Así se migran sin pedir a nadie que cambie su contraseña (solo en el login se conoce la clave en claro).
     */
    private void migrarSiHaceFalta(Usuario u, String clave) {
        if (hasher.necesitaActualizar(u.passwordHash())) {
            usuarios.actualizarClave(u.id(), hasher.cifrar(clave));
            log.info("Contraseña de '{}' migrada a BCrypt.", u.username());
        }
    }
}
