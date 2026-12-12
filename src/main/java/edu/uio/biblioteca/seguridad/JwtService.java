package edu.uio.biblioteca.seguridad;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Emite y verifica tokens JWT firmados con HMAC-SHA256 (HS256).
 * Un JWT son tres partes en Base64URL separadas por puntos: cabecera.contenido.firma.
 * La firma se calcula con la clave secreta, así que nadie puede cambiar el contenido sin invalidarla.
 */
@Service
public class JwtService {

    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64D = Base64.getUrlDecoder();
    private static final String CABECERA = B64.encodeToString(
            "{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));

    private final byte[] clave;
    private final long minutos;
    private final JsonMapper json = JsonMapper.builder().build();

    public JwtService(@Value("${biblioteca.jwt.clave}") String clave,
                      @Value("${biblioteca.jwt.minutos:120}") long minutos) {
        if (clave == null || clave.length() < 32) {
            throw new IllegalStateException(
                    "Define la variable de entorno JWT_CLAVE con al menos 32 caracteres (ver .env.example).");
        }
        this.clave = clave.getBytes(StandardCharsets.UTF_8);
        this.minutos = minutos;
    }

    public record TokenEmitido(String token, Instant expira) {
    }

    /** Contenido verificado del token: el usuario y el identificador de su sesión (jti). */
    public record TokenVerificado(UsuarioAutenticado usuario, String sesionId) {
    }

    /** Emite el token de la sesión {@code sesionId} (ver SesionesActivas). */
    public TokenEmitido emitir(UsuarioAutenticado u, String sesionId) {
        Instant ahora = Instant.now();
        Instant expira = ahora.plusSeconds(minutos * 60);
        Map<String, Object> contenido = new LinkedHashMap<>();
        contenido.put("jti", sesionId);
        contenido.put("sub", u.username());
        contenido.put("uid", u.id());
        contenido.put("nombre", u.nombre());
        contenido.put("rol", u.rol());
        contenido.put("iat", ahora.getEpochSecond());
        contenido.put("exp", expira.getEpochSecond());
        String cuerpo = B64.encodeToString(json.writeValueAsBytes(contenido));
        String firmado = CABECERA + "." + cuerpo;
        return new TokenEmitido(firmado + "." + B64.encodeToString(firmar(firmado)), expira);
    }

    /**
     * Devuelve el usuario y su sesión si el token es auténtico y no ha vencido; vacío en cualquier otro caso.
     * Que la sesión siga abierta lo decide después SesionesActivas.
     */
    public Optional<TokenVerificado> verificar(String token) {
        if (token == null) {
            return Optional.empty();
        }
        String[] partes = token.split("\\.");
        if (partes.length != 3 || !CABECERA.equals(partes[0])) {
            return Optional.empty();
        }
        try {
            byte[] firmaRecibida = B64D.decode(partes[2]);
            byte[] firmaCorrecta = firmar(partes[0] + "." + partes[1]);
            if (!MessageDigest.isEqual(firmaRecibida, firmaCorrecta)) {
                return Optional.empty();
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> c = json.readValue(B64D.decode(partes[1]), Map.class);
            long exp = ((Number) c.get("exp")).longValue();
            if (Instant.now().getEpochSecond() >= exp) {
                return Optional.empty();
            }
            if (!(c.get("jti") instanceof String sesionId)) {
                return Optional.empty(); // tokens sin sesión (emitidos antes de este cambio) ya no valen
            }
            return Optional.of(new TokenVerificado(new UsuarioAutenticado(((Number) c.get("uid")).longValue(),
                    (String) c.get("sub"), (String) c.get("nombre"), (String) c.get("rol")), sesionId));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    private byte[] firmar(String datos) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(clave, "HmacSHA256"));
            return mac.doFinal(datos.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se pudo firmar el token", e);
        }
    }
}
