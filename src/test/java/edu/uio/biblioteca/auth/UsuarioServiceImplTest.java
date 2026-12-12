package edu.uio.biblioteca.auth;

import edu.uio.biblioteca.auth.dto.UsuarioRequest;
import edu.uio.biblioteca.auth.dto.UsuarioResponse;
import edu.uio.biblioteca.auth.model.Usuario;
import edu.uio.biblioteca.auth.repository.UsuarioRepository;
import edu.uio.biblioteca.auth.service.UsuarioServiceImpl;
import edu.uio.biblioteca.comun.AccesoDenegadoException;
import edu.uio.biblioteca.comun.ConflictoException;
import edu.uio.biblioteca.seguridad.PasswordHasher;
import edu.uio.biblioteca.seguridad.UsuarioAutenticado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UsuarioServiceImplTest {

    private static final UsuarioAutenticado ADMIN = new UsuarioAutenticado(1, "admin", "Administrador", "ADMIN");
    private static final UsuarioAutenticado BIBLIOTECARIO = new UsuarioAutenticado(2, "ana", "Ana", "BIBLIOTECARIO");

    private UsuariosEnMemoria repo;
    private UsuarioServiceImpl service;

    @BeforeEach
    void preparar() {
        repo = new UsuariosEnMemoria();
        service = new UsuarioServiceImpl(repo, new PasswordHasher());
    }

    private static UsuarioRequest datos(String cedula, String username) {
        return new UsuarioRequest(cedula, "Carla Mora", username, "Clave2026", "BIBLIOTECARIO");
    }

    @Test
    void elAdministradorRegistraYLaClaveNoSeGuardaEnTextoPlano() {
        UsuarioResponse creado = service.registrar(datos("1704567898", "CMora"), ADMIN);
        assertEquals("cmora", creado.username());
        assertTrue(creado.activo());
        assertNotEquals("Clave2026", repo.datos.get(0).passwordHash());
    }

    @Test
    void unBibliotecarioNoPuedeRegistrarUsuarios() {
        assertThrows(AccesoDenegadoException.class, () -> service.registrar(datos("1704567898", "cmora"), BIBLIOTECARIO));
        assertThrows(AccesoDenegadoException.class, () -> service.listar(BIBLIOTECARIO));
    }

    @Test
    void cedulaOUsuarioRepetidosSonConflictoEnSuCampo() {
        service.registrar(datos("1704567898", "cmora"), ADMIN);
        ConflictoException cedula = assertThrows(ConflictoException.class,
                () -> service.registrar(datos("1704567898", "otro"), ADMIN));
        assertEquals(Set.of("cedula"), cedula.getErrores().keySet());
        ConflictoException usuario = assertThrows(ConflictoException.class,
                () -> service.registrar(datos("0912345675", "cmora"), ADMIN));
        assertEquals(Set.of("username"), usuario.getErrores().keySet());
    }

    static class UsuariosEnMemoria implements UsuarioRepository {
        final List<Usuario> datos = new ArrayList<>();

        @Override
        public Optional<Usuario> buscarPorUsername(String username) {
            return datos.stream().filter(u -> u.username().equals(username)).findFirst();
        }

        @Override
        public Optional<Usuario> buscarPorId(long id) {
            return datos.stream().filter(u -> u.id() == id).findFirst();
        }

        @Override
        public List<Usuario> listar() {
            return datos;
        }

        @Override
        public boolean existeUsername(String username) {
            return buscarPorUsername(username).isPresent();
        }

        @Override
        public boolean existeCedula(String cedula) {
            return datos.stream().anyMatch(u -> u.cedula().equals(cedula));
        }

        @Override
        public Usuario guardar(Usuario u) {
            Usuario g = new Usuario((long) datos.size() + 10, u.cedula(), u.username(), u.nombre(), u.passwordHash(),
                    u.rol(), u.activo(), LocalDateTime.now());
            datos.add(g);
            return g;
        }

        @Override
        public void cambiarActivo(long id, boolean activo) {
        }

        @Override
        public void actualizarClave(long id, String passwordHash) {
        }
    }
}
