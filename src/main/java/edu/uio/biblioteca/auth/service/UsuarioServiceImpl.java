package edu.uio.biblioteca.auth.service;

import edu.uio.biblioteca.auth.dto.RegistroRequest;
import edu.uio.biblioteca.auth.dto.UsuarioRequest;
import edu.uio.biblioteca.auth.dto.UsuarioResponse;
import edu.uio.biblioteca.auth.model.Usuario;
import edu.uio.biblioteca.auth.repository.UsuarioRepository;
import edu.uio.biblioteca.comun.AccesoDenegadoException;
import edu.uio.biblioteca.comun.ConflictoException;
import edu.uio.biblioteca.comun.RecursoNoEncontradoException;
import edu.uio.biblioteca.seguridad.PasswordHasher;
import edu.uio.biblioteca.seguridad.UsuarioAutenticado;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;

@Service
public class UsuarioServiceImpl implements UsuarioService {

    private final UsuarioRepository usuarios;
    private final PasswordHasher hasher;

    public UsuarioServiceImpl(UsuarioRepository usuarios, PasswordHasher hasher) {
        this.usuarios = usuarios;
        this.hasher = hasher;
    }

    @Override
    public List<UsuarioResponse> listar(UsuarioAutenticado quien) {
        exigirAdministrador(quien);
        return usuarios.listar().stream().map(UsuarioResponse::de).toList();
    }

    @Override
    public UsuarioResponse registrar(UsuarioRequest datos, UsuarioAutenticado quien) {
        exigirAdministrador(quien);
        return crear(datos.cedula(), datos.nombre(), datos.username(), datos.password(), datos.rol());
    }

    @Override
    public UsuarioResponse registrarCuenta(RegistroRequest datos) {
        return crear(datos.cedula(), datos.nombre(), datos.username(), datos.password(), Usuario.BIBLIOTECARIO);
    }

    private UsuarioResponse crear(String cedulaTxt, String nombre, String usernameTxt, String clave, String rol) {
        String cedula = cedulaTxt.trim();
        String username = usernameTxt.trim().toLowerCase(Locale.ROOT);
        if (usuarios.existeCedula(cedula)) {
            throw new ConflictoException("cedula", "Ya existe un usuario con esa cédula.");
        }
        if (usuarios.existeUsername(username)) {
            throw new ConflictoException("username", "Ese nombre de usuario ya existe.");
        }
        Usuario nuevo = new Usuario(null, cedula, username, nombre.trim(), hasher.cifrar(clave), rol, true, null);
        return UsuarioResponse.de(usuarios.guardar(nuevo));
    }

    @Override
    public UsuarioResponse cambiarActivo(long id, boolean activo, UsuarioAutenticado quien) {
        exigirAdministrador(quien);
        Usuario u = usuarios.buscarPorId(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe un usuario con id " + id + "."));
        if (u.id() == quien.id() && !activo) {
            throw new ConflictoException("No puedes desactivar tu propia cuenta.");
        }
        if (activo && u.passwordHash() == null) {
            throw new ConflictoException("La cuenta no tiene contraseña: regístrala de nuevo para activarla.");
        }
        usuarios.cambiarActivo(id, activo);
        return UsuarioResponse.de(usuarios.buscarPorId(id).orElseThrow());
    }

    private static void exigirAdministrador(UsuarioAutenticado quien) {
        if (quien == null || !Usuario.ADMIN.equals(quien.rol())) {
            throw new AccesoDenegadoException("Solo un administrador puede gestionar usuarios.");
        }
    }
}
