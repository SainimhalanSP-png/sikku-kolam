package sikku.people;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Passwords are never stored. What is stored is the result of running the password and a random salt through
 * PBKDF2 many times, which is slow on purpose: checking one password takes a moment, guessing millions does not pay.
 */
final class Passwords {

    private static final int ROUNDS = 210_000;
    private static final SecureRandom RANDOM = new SecureRandom();

    private Passwords() {}

    static String hash(String password) {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        Base64.Encoder encoder = Base64.getEncoder();
        return ROUNDS + ":" + encoder.encodeToString(salt) + ":" + encoder.encodeToString(stretch(password, salt, ROUNDS));
    }

    static boolean matches(String password, String stored) {
        String[] parts = stored.split(":");
        Base64.Decoder decoder = Base64.getDecoder();
        byte[] expected = decoder.decode(parts[2]);
        return MessageDigest.isEqual(expected, stretch(password, decoder.decode(parts[1]), Integer.parseInt(parts[0])));
    }

    private static byte[] stretch(String password, byte[] salt, int rounds) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, rounds, 256);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA512").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
