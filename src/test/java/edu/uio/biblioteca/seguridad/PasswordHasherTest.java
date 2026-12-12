package edu.uio.biblioteca.seguridad;

import edu.uio.biblioteca.comun.ValidacionException;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.util.Base64;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordHasherTest {

    private final PasswordHasher hasher = new PasswordHasher(10);

    @Test
    void guardaUnHashBcryptYNuncaLaContrasenaEnTextoPlano() {
        String hash = hasher.cifrar("Clave2026");

        assertTrue(hash.startsWith("$2a$10$"), hash);
        assertEquals(60, hash.length());
        assertFalse(hash.contains("Clave2026"));
        assertTrue(PasswordHasher.esBcrypt(hash));
    }

    @Test
    void verificaLaContrasenaCorrectaYRechazaLaIncorrecta() {
        String hash = hasher.cifrar("Clave2026");

        assertTrue(hasher.coincide("Clave2026", hash));
        assertFalse(hasher.coincide("clave2026", hash));
        assertFalse(hasher.coincide("", hash));
        assertFalse(hasher.coincide(null, hash));
        assertFalse(hasher.coincide("Clave2026", null));
        assertFalse(hasher.coincide("Clave2026", "texto-que-no-es-un-hash"));
    }

    @Test
    void cadaContrasenaTieneSuPropiaSalAunqueSeanIguales() {
        // Dos usuarios con la misma contraseña: hashes y sales distintos, y ambos se verifican.
        String usuario1 = hasher.cifrar("MismaClave1");
        String usuario2 = hasher.cifrar("MismaClave1");

        assertNotEquals(usuario1, usuario2);
        assertNotEquals(PasswordHasher.salDe(usuario1), PasswordHasher.salDe(usuario2));
        assertTrue(hasher.coincide("MismaClave1", usuario1));
        assertTrue(hasher.coincide("MismaClave1", usuario2));
    }

    @Test
    void lasSalesNoSeRepitenEntreMuchosUsuarios() {
        Set<String> sales = new HashSet<>();
        for (int i = 0; i < 20; i++) {
            sales.add(PasswordHasher.salDe(hasher.cifrar("Clave" + (i % 2) + "x2026")));
        }
        assertEquals(20, sales.size());
    }

    @Test
    void rechazaContrasenasDeMasDe72Bytes() {
        // BCrypt ignora lo que pasa de 72 bytes: se rechaza para no aceptar contraseñas "recortadas".
        assertThrows(ValidacionException.class, () -> hasher.cifrar("a".repeat(73)));
        assertFalse(hasher.coincide("a".repeat(73), hasher.cifrar("a".repeat(72))));
    }

    @Test
    void sigueVerificandoLasCuentasAntiguasDePbkdf2YPideMigrarlas() throws Exception {
        String antiguo = pbkdf2("Clave2026", 1000);

        assertTrue(hasher.coincide("Clave2026", antiguo));
        assertFalse(hasher.coincide("Otra2026", antiguo));
        assertTrue(hasher.necesitaActualizar(antiguo));
        assertFalse(hasher.necesitaActualizar(hasher.cifrar("Clave2026")));
    }

    @Test
    void pideReCifrarSiCambiaElCosto() {
        String costo10 = hasher.cifrar("Clave2026");
        assertTrue(new PasswordHasher(12).necesitaActualizar(costo10));
        assertTrue(new PasswordHasher(12).coincide("Clave2026", costo10));
    }

    /** Hash en el formato anterior pbkdf2_sha256$iteraciones$sal$hash. */
    static String pbkdf2(String clave, int iteraciones) throws Exception {
        byte[] sal = "sal-de-prueba-16".getBytes();
        byte[] hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(new PBEKeySpec(clave.toCharArray(), sal, iteraciones, 256)).getEncoded();
        return "pbkdf2_sha256$" + iteraciones + "$" + Base64.getEncoder().encodeToString(sal) + "$"
                + Base64.getEncoder().encodeToString(hash);
    }
}
