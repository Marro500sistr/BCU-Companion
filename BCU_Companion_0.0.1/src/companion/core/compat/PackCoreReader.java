package companion.core.compat;

import companion.model.CoreVersion;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.regex.*;
import javax.crypto.Cipher;
import javax.crypto.spec.*;

/**
 * Core con el que se creó un pack (desc.BCU_VERSION).
 * En .pack.bcuzip la descripción va cifrada con una clave que el propio archivo guarda en su cabecera
 * (formato de common.io.PackLoader): cabecera(16) + clave(16) + tamaño(4, little-endian) + desc(AES/CBC).
 * Solo se lee la descripción; el contenido del pack no se toca.
 */
public final class PackCoreReader {
    private PackCoreReader() {}

    private static final Pattern BCU_VERSION = Pattern.compile("\"BCU_VERSION\"\\s*:\\s*\"([^\"]+)\"");
    private static final int BLOCK = 16, MAX_DESC = 64 << 20;

    public static CoreVersion fromZip(File zip) {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(zip)))) {
            byte[] head = new byte[BLOCK], key = new byte[BLOCK], len = new byte[4];
            in.readFully(head);
            if (!Arrays.equals(head, md5("battlecatsultimate"))) return CoreVersion.UNKNOWN;
            in.readFully(key); in.readFully(len);
            int size = (len[0] & 0xff) | (len[1] & 0xff) << 8 | (len[2] & 0xff) << 16 | (len[3] & 0xff) << 24;
            if (size <= 0 || size > MAX_DESC) return CoreVersion.UNKNOWN;
            byte[] enc = new byte[(size & 0xF) == 0 ? size : (size | 0xF) + 1];
            in.readFully(enc);
            Cipher c = Cipher.getInstance("AES/CBC/NOPADDING");
            c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new IvParameterSpec(md5("battlecatsultimate")));
            String json = new String(c.doFinal(enc), 0, size, StandardCharsets.UTF_8);
            Matcher m = BCU_VERSION.matcher(json);
            return m.find() ? CoreVersion.parse(m.group(1)) : CoreVersion.UNKNOWN;
        } catch (Exception e) { return CoreVersion.UNKNOWN; }
    }

    private static byte[] md5(String s) throws Exception {
        return Arrays.copyOf(MessageDigest.getInstance("MD5").digest(s.getBytes(StandardCharsets.UTF_8)), BLOCK);
    }
}
