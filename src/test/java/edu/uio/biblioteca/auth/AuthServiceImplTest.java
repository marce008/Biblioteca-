package edu.uio.biblioteca.auth;

import edu.uio.biblioteca.auth.dto.LoginRequest;
import edu.uio.biblioteca.auth.dto.LoginResponse;
import edu.uio.biblioteca.auth.model.Usuario;
import edu.uio.biblioteca.auth.repository.UsuarioRepository;
import edu.uio.biblioteca.auth.service.AuthServiceImpl;
import edu.uio.biblioteca.auth.service.CredencialesInvalidasException;
import edu.uio.biblioteca.seguridad.JwtFiltro;
import edu.uio.biblioteca.seguridad.JwtService;
import edu.uio.biblioteca.seguridad.PasswordHasher;
import edu.uio.biblioteca.seguridad.SesionesActivas;
import edu.uio.biblioteca.seguridad.UsuarioAutenticado;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Base64;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Login con BCrypt, migración de cuentas antiguas y acceso a rutas protegidas antes y después de cerrar la sesión. */
class AuthServiceImplTest {

    /** Reloj que avanza solo cuando la prueba lo pide. */
    static final class RelojManual extends Clock {
        long ms = 5_000_000;

        @Override
        public long millis() {
            return ms;
        }

        @Override
        public Instant instant() {
            return Instant.ofEpochMilli(ms);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }

    private final PasswordHasher hasher = new PasswordHasher(10);
    private final JwtService jwt = new JwtService("clave-de-prueba-de-al-menos-32-caracteres-xyz", 120);
    private final RelojManual reloj = new RelojManual();
    private final SesionesActivas sesiones = new SesionesActivas(20, 10, reloj);
    private final JwtFiltro filtro = new JwtFiltro(jwt, sesiones);
    private UsuarioRepository repo;
    private AuthServiceImpl service;

    @BeforeEach
    void preparar() {
        repo = mock(UsuarioRepository.class);
        service = new AuthServiceImpl(repo, hasher, jwt, sesiones);
    }

    private void existe(String username, String hash) {
        when(repo.buscarPorUsername(username)).thenReturn(Optional.of(
                new Usuario(7L, "1710034065", username, "Carla Mora", hash, "BIBLIOTECARIO", true, null)));
    }

    @Test
    void iniciaSesionConLaContrasenaCifradaConBcrypt() {
        existe("cmora", hasher.cifrar("Clave2026"));

        LoginResponse r = service.iniciarSesion(new LoginRequest("CMora ", "Clave2026"));

        assertNotNull(r.token());
        assertEquals(20, r.inactividadSegundos());
        assertTrue(jwt.verificar(r.token()).isPresent());
        verify(repo, never()).actualizarClave(anyLong(), anyString());
    }

    @Test
    void rechazaLaContrasenaIncorrecta() {
        existe("cmora", hasher.cifrar("Clave2026"));
        assertThrows(CredencialesInvalidasException.class,
                () -> service.iniciarSesion(new LoginRequest("cmora", "Clave2027")));
    }

    @Test
    void migraABcryptLasCuentasAntiguasDePbkdf2AlIniciarSesion() throws Exception {
        existe("cmora", pbkdf2("Clave2026"));

        service.iniciarSesion(new LoginRequest("cmora", "Clave2026"));

        ArgumentCaptor<String> nuevo = ArgumentCaptor.forClass(String.class);
        verify(repo).actualizarClave(eq(7L), nuevo.capture());
        assertTrue(PasswordHasher.esBcrypt(nuevo.getValue()));
        assertTrue(hasher.coincide("Clave2026", nuevo.getValue()));
    }

    @Test
    void lasRutasProtegidasSeAceptanConSesionYSeRechazanTrasElLogout() throws Exception {
        existe("cmora", hasher.cifrar("Clave2026"));
        String token = service.iniciarSesion(new LoginRequest("cmora", "Clave2026")).token();

        MockHttpServletResponse antes = pedir("/api/v1/libros", token);
        assertEquals(200, antes.getStatus());

        service.cerrarSesion(jwt.verificar(token).orElseThrow().sesionId());

        MockHttpServletResponse despues = pedir("/api/v1/libros", token);
        assertEquals(401, despues.getStatus());
        assertEquals("cerrada", despues.getHeader(JwtFiltro.CABECERA_SESION));
    }

    @Test
    void elServidorRechazaElTokenDeUnaSesionInactiva() throws Exception {
        existe("cmora", hasher.cifrar("Clave2026"));
        String token = service.iniciarSesion(new LoginRequest("cmora", "Clave2026")).token();

        reloj.ms += 15_000;
        assertEquals(200, pedir("/api/v1/auth/actividad", token).getStatus()); // la actividad reinicia el contador
        reloj.ms += 29_000;
        assertEquals(200, pedir("/api/v1/libros", token).getStatus());
        reloj.ms += 31_000; // 20 s + 10 s de margen sin actividad

        MockHttpServletResponse r = pedir("/api/v1/libros", token);
        assertEquals(401, r.getStatus());
        assertEquals("inactiva", r.getHeader(JwtFiltro.CABECERA_SESION));
        assertTrue(r.getContentAsString().contains("inactividad"));
    }

    @Test
    void sinTokenOConTokenAlteradoNoSeEntra() throws Exception {
        existe("cmora", hasher.cifrar("Clave2026"));
        String token = service.iniciarSesion(new LoginRequest("cmora", "Clave2026")).token();

        assertEquals(401, pedir("/api/v1/libros", null).getStatus());
        assertEquals(401, pedir("/api/v1/libros", token.substring(0, token.length() - 2) + "xx").getStatus());
    }

    private MockHttpServletResponse pedir(String ruta, String token) throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", ruta);
        if (token != null) {
            req.addHeader("Authorization", "Bearer " + token);
        }
        MockHttpServletResponse res = new MockHttpServletResponse();
        FilterChain cadena = (rq, rs) -> {
            assertNotNull(rq.getAttribute(UsuarioAutenticado.ATRIBUTO));
            ((MockHttpServletResponse) rs).setStatus(200);
        };
        filtro.doFilter(req, res, cadena);
        return res;
    }

    private static String pbkdf2(String clave) throws Exception {
        byte[] sal = "sal-de-prueba-16".getBytes();
        byte[] hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(new PBEKeySpec(clave.toCharArray(), sal, 1000, 256)).getEncoded();
        return "pbkdf2_sha256$1000$" + Base64.getEncoder().encodeToString(sal) + "$" + Base64.getEncoder().encodeToString(hash);
    }
}
