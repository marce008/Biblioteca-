package edu.uio.biblioteca.seguridad;

import edu.uio.biblioteca.comun.ApiError;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.Optional;

/**
 * Protege /api/v1/**: exige "Authorization: Bearer &lt;token&gt;" válido, salvo en el login y el registro.
 * Además del token (firma y vencimiento), la sesión debe seguir abierta en {@link SesionesActivas}:
 * un token de una sesión cerrada por el usuario o por inactividad se rechaza con 401.
 * El SOAP (/ws) no pasa por aquí: lo usa el sistema externo, no los usuarios del front.
 */
public class JwtFiltro extends OncePerRequestFilter {

    /** Cabecera de las respuestas 401 que indica por qué terminó la sesión (el front muestra el mensaje adecuado). */
    public static final String CABECERA_SESION = "X-Sesion";
    /** Atributo de la petición con el identificador de la sesión (jti), para el logout. */
    public static final String ATRIBUTO_SESION = "sesionId";

    private static final String RUTA_PROTEGIDA = "/api/v1/";
    private static final String RUTA_LOGIN = "/api/v1/auth/login";
    private static final String RUTA_REGISTRO = "/api/v1/auth/registro";

    private final JwtService jwtService;
    private final SesionesActivas sesiones;
    // Jackson 3 ya trae soporte para fechas de java.time (OffsetDateTime de ApiError).
    private final JsonMapper json = JsonMapper.builder().build();

    public JwtFiltro(JwtService jwtService, SesionesActivas sesiones) {
        this.jwtService = jwtService;
        this.sesiones = sesiones;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest req) {
        String ruta = req.getRequestURI();
        return !ruta.startsWith(RUTA_PROTEGIDA)
                || ruta.equals(RUTA_LOGIN)
                || ruta.equals(RUTA_REGISTRO)
                || "OPTIONS".equalsIgnoreCase(req.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain cadena)
            throws ServletException, IOException {
        String cabecera = req.getHeader("Authorization");
        String token = cabecera != null && cabecera.startsWith("Bearer ") ? cabecera.substring(7).trim() : null;
        Optional<JwtService.TokenVerificado> verificado = jwtService.verificar(token);
        if (verificado.isEmpty()) {
            rechazar(req, res, token == null ? "sin-token" : "invalida",
                    token == null ? "Inicia sesión para continuar." : "La sesión venció o no es válida. Vuelve a iniciar sesión.");
            return;
        }
        String sesionId = verificado.get().sesionId();
        SesionesActivas.Estado estado = sesiones.registrarActividad(sesionId);
        if (estado == SesionesActivas.Estado.INACTIVA) {
            rechazar(req, res, "inactiva", "Tu sesión se cerró por inactividad. Vuelve a iniciar sesión.");
            return;
        }
        if (estado == SesionesActivas.Estado.CERRADA) {
            rechazar(req, res, "cerrada", "La sesión ya fue cerrada. Vuelve a iniciar sesión.");
            return;
        }
        req.setAttribute(UsuarioAutenticado.ATRIBUTO, verificado.get().usuario());
        req.setAttribute(ATRIBUTO_SESION, sesionId);
        try {
            cadena.doFilter(req, res);
        } finally {
            // Una petición larga (por ejemplo un lote de carga CSV) también cuenta como actividad al terminar.
            sesiones.registrarActividad(sesionId);
        }
    }

    private void rechazar(HttpServletRequest req, HttpServletResponse res, String motivo, String mensaje) throws IOException {
        res.setStatus(HttpStatus.UNAUTHORIZED.value());
        res.setHeader(CABECERA_SESION, motivo);
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.setCharacterEncoding("UTF-8");
        json.writeValue(res.getOutputStream(), ApiError.de(401, "Unauthorized", mensaje, req.getRequestURI(), null));
    }
}
