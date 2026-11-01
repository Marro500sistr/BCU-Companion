package companion.core;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.security.*;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.*;

/**
 * Cifrado de las aventuras (packs). Contenido: AES-256-GCM con una clave K aleatoria por pack.
 * K se guarda envuelta con la contraseña (PBKDF2-SHA256, 120000 vueltas) y, si el pack es "bloqueado" (se juega sin contraseña, como en BCU),
 * también ofuscada para que el programa pueda abrirlo. La contraseña es lo único que desbloquea la edición.
 * Vault.key = clave de la aventura abierta (null = sin cifrar).
 */
public final class Vault {
    private static final byte[] MAGIC = {'C', 'A', 'D', 'V'};
    private static final SecureRandom RND = new SecureRandom();
    public static volatile byte[] key;

    private Vault() {}

    public static boolean isEnc(byte[] b) {
        return b != null && b.length > 16 && b[0] == MAGIC[0] && b[1] == MAGIC[1] && b[2] == MAGIC[2] && b[3] == MAGIC[3];
    }

    /** Lee un archivo de contenido; si está cifrado lo descifra con la clave de la aventura abierta. */
    public static byte[] read(File f) throws IOException {
        byte[] b = Files.readAllBytes(f.toPath());
        if (!isEnc(b)) return b;
        if (key == null) throw new IOException("Contenido cifrado de una aventura: falta su clave");
        try { return dec(b, key); } catch (GeneralSecurityException e) { throw new IOException("No se pudo descifrar " + f.getName()); }
    }

    public static byte[] random(int n) { byte[] b = new byte[n]; RND.nextBytes(b); return b; }

    public static byte[] enc(byte[] data, byte[] k) {
        try {
            byte[] iv = random(12);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(k, "AES"), new GCMParameterSpec(128, iv));
            byte[] ct = c.doFinal(data), out = new byte[4 + 12 + ct.length];
            System.arraycopy(MAGIC, 0, out, 0, 4); System.arraycopy(iv, 0, out, 4, 12); System.arraycopy(ct, 0, out, 16, ct.length);
            return out;
        } catch (GeneralSecurityException e) { throw new IllegalStateException(e); }
    }

    /** Falla con AEADBadTagException si la clave / contraseña no es la correcta. */
    public static byte[] dec(byte[] b, byte[] k) throws GeneralSecurityException {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(k, "AES"), new GCMParameterSpec(128, b, 4, 12));
        return c.doFinal(b, 16, b.length - 16);
    }

    public static byte[] kdf(String password, byte[] salt) {
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(new PBEKeySpec(password.toCharArray(), salt, 120000, 256)).getEncoded();
        } catch (GeneralSecurityException e) { throw new IllegalStateException(e); }
    }

    /** Ofuscación reversible (XOR) de K para los packs que se juegan sin contraseña. */
    public static byte[] obf(byte[] k) {
        try {
            byte[] m = MessageDigest.getInstance("SHA-256").digest("BCU-Companion-adventure".getBytes("UTF-8")), o = new byte[k.length];
            for (int i = 0; i < k.length; i++) o[i] = (byte) (k[i] ^ m[i % m.length]);
            return o;
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
}
