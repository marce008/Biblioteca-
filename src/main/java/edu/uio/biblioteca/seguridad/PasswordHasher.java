package edu.uio.biblioteca.seguridad;

import org.springframework.stereotype.Component;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Cifra contraseñas con PBKDF2-HMAC-SHA256 (310 000 iteraciones y sal aleatoria).
 * Formato guardado: pbkdf2_sha256$iteraciones$sal$hash.
 */
@Component
public class PasswordHasher {

    private static final String ALGORITMO = "PBKDF2WithHmacSHA256";
    private static final int ITERACIONES = 310_000;
    private static final SecureRandom AZAR = new SecureRandom();

    public String cifrar(String clave) {
        byte[] sal = new byte[16];
        AZAR.nextBytes(sal);
        return "pbkdf2_sha256$" + ITERACIONES + "$"
                + Base64.getEncoder().encodeToString(sal) + "$"
                + Base64.getEncoder().encodeToString(derivar(clave, sal, ITERACIONES));
    }

    public boolean coincide(String clave, String guardado) {
        if (clave == null || guardado == null) {
            return false;
        }
        try {
            String[] partes = guardado.split("\\$", -1);
            if (partes.length != 4 || !"pbkdf2_sha256".equals(partes[0])) {
                return false;
            }
            int iteraciones = Integer.parseInt(partes[1]);
            if (iteraciones < 1 || iteraciones > 1_000_000) {
                return false;
            }
            byte[] sal = Base64.getDecoder().decode(partes[2]);
            byte[] esperado = Base64.getDecoder().decode(partes[3]);
            // Comparación en tiempo constante: no revela cuántos bytes coinciden.
            return MessageDigest.isEqual(esperado, derivar(clave, sal, iteraciones));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private byte[] derivar(String clave, byte[] sal, int iteraciones) {
        PBEKeySpec spec = new PBEKeySpec(clave.toCharArray(), sal, iteraciones, 256);
        try {
            return SecretKeyFactory.getInstance(ALGORITMO).generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se pudo procesar la contraseña", e);
        } finally {
            spec.clearPassword();
        }
    }
}
