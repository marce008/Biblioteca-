package edu.uio.biblioteca.seguridad;

import edu.uio.biblioteca.comun.ValidacionException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.regex.Pattern;

/**
 * Cifra y verifica contraseñas con BCrypt.
 *
 * <p>BCrypt genera por sí mismo una <b>sal aleatoria de 16 bytes para cada contraseña</b> y la guarda dentro del
 * propio hash, junto con el costo: {@code $2a$12$<sal de 22 caracteres><hash de 31 caracteres>} (60 caracteres).
 * Por eso dos usuarios con la misma contraseña tienen hashes distintos y no hace falta una columna para la sal.
 * La verificación usa {@code BCryptPasswordEncoder.matches}, que lee la sal y el costo del hash guardado.
 *
 * <p>Compatibilidad: las cuentas creadas antes con PBKDF2 ({@code pbkdf2_sha256$...}) se siguen pudiendo verificar,
 * y {@link #necesitaActualizar} indica que deben re-cifrarse con BCrypt al iniciar sesión.
 */
@Component
public class PasswordHasher {

    /** Costo por defecto: 2^12 rondas (OWASP recomienda 10 como mínimo). */
    public static final int COSTO_POR_DEFECTO = 12;
    /** BCrypt solo usa los primeros 72 bytes de la contraseña. */
    public static final int MAXIMO_BYTES = 72;

    private static final Pattern BCRYPT = Pattern.compile("^\\$2[aby]?\\$\\d{2}\\$[./A-Za-z0-9]{53}$");
    private static final String LEGADO = "pbkdf2_sha256";

    private final BCryptPasswordEncoder bcrypt;

    /** Para pruebas unitarias (sin Spring). */
    public PasswordHasher() {
        this(COSTO_POR_DEFECTO);
    }

    @Autowired
    public PasswordHasher(@Value("${biblioteca.seguridad.bcrypt-costo:12}") int costo) {
        if (costo < 10 || costo > 16) {
            throw new IllegalStateException("BCRYPT_COSTO debe estar entre 10 y 16.");
        }
        // SecureRandom: BCrypt toma de aquí la sal de cada contraseña.
        this.bcrypt = new BCryptPasswordEncoder(BCryptPasswordEncoder.BCryptVersion.$2A, costo, new SecureRandom());
    }

    /** Devuelve el hash BCrypt (con su sal única incluida). Nunca se guarda la contraseña en texto plano. */
    public String cifrar(String clave) {
        if (clave == null || clave.isEmpty()) {
            throw new ValidacionException("password", "La contraseña es obligatoria.");
        }
        if (clave.getBytes(StandardCharsets.UTF_8).length > MAXIMO_BYTES) {
            throw new ValidacionException("password", "La contraseña es demasiado larga (máximo 72 caracteres).");
        }
        return bcrypt.encode(clave);
    }

    /** Compara la contraseña escrita con el hash guardado (BCrypt; también acepta el formato PBKDF2 anterior). */
    public boolean coincide(String clave, String guardado) {
        if (clave == null || guardado == null) {
            return false;
        }
        if (esBcrypt(guardado)) {
            return clave.getBytes(StandardCharsets.UTF_8).length <= MAXIMO_BYTES && bcrypt.matches(clave, guardado);
        }
        return coincideLegado(clave, guardado);
    }

    /** true si el hash no es BCrypt (cuenta antigua) o tiene un costo distinto al configurado. */
    public boolean necesitaActualizar(String guardado) {
        return guardado != null && (!esBcrypt(guardado) || bcrypt.upgradeEncoding(guardado));
    }

    /** La sal que BCrypt guardó dentro del hash (22 caracteres tras "$2a$12$"). Útil para comprobar que es única. */
    public static String salDe(String hashBcrypt) {
        if (!esBcrypt(hashBcrypt)) {
            throw new IllegalArgumentException("No es un hash BCrypt.");
        }
        return hashBcrypt.substring(7, 29);
    }

    public static boolean esBcrypt(String guardado) {
        return guardado != null && BCRYPT.matcher(guardado).matches();
    }

    /** Solo verificación del formato anterior pbkdf2_sha256$iteraciones$sal$hash (ya no se generan hashes así). */
    private static boolean coincideLegado(String clave, String guardado) {
        try {
            String[] partes = guardado.split("\\$", -1);
            if (partes.length != 4 || !LEGADO.equals(partes[0])) {
                return false;
            }
            int iteraciones = Integer.parseInt(partes[1]);
            if (iteraciones < 1 || iteraciones > 1_000_000) {
                return false;
            }
            byte[] sal = Base64.getDecoder().decode(partes[2]);
            byte[] esperado = Base64.getDecoder().decode(partes[3]);
            PBEKeySpec spec = new PBEKeySpec(clave.toCharArray(), sal, iteraciones, 256);
            try {
                byte[] calculado = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
                return MessageDigest.isEqual(esperado, calculado); // tiempo constante
            } finally {
                spec.clearPassword();
            }
        } catch (IllegalArgumentException | GeneralSecurityException e) {
            return false;
        }
    }
}
