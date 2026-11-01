package companion.core.compat;

import companion.model.CoreVersion;
import java.io.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import java.util.zip.*;

/**
 * Lee el core de un BCU-*.jar SIN ejecutarlo ni cargar sus clases: parsea el constant pool de
 * common/io/assets/AssetLoader.class y toma la constante CORE_VER (ej. "0.7.8.2").
 */
public final class JarInspector {
    private JarInspector() {}

    private static final String ENTRY = "common/io/assets/AssetLoader.class";
    private static final Pattern VER = Pattern.compile("\\d+\\.\\d+\\.\\d+(\\.\\d+)*");
    private static final Map<String, CoreVersion> CACHE = new ConcurrentHashMap<>();

    public static CoreVersion coreOf(File jar) {
        String key = jar.getAbsolutePath() + "|" + jar.lastModified();
        CoreVersion c = CACHE.get(key);
        if (c == null) { c = read(jar); CACHE.put(key, c); }
        return c;
    }

    private static CoreVersion read(File jar) {
        try (ZipFile z = new ZipFile(jar)) {
            ZipEntry e = z.getEntry(ENTRY);
            if (e == null) return CoreVersion.UNKNOWN;
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(z.getInputStream(e)))) {
                return fromConstantPool(in);
            }
        } catch (Exception ex) { return CoreVersion.UNKNOWN; }
    }

    static CoreVersion fromConstantPool(DataInputStream in) throws IOException {
        if (in.readInt() != 0xCAFEBABE) return CoreVersion.UNKNOWN;
        in.readUnsignedShort(); in.readUnsignedShort();
        int n = in.readUnsignedShort();
        List<String> utf = new ArrayList<>();
        for (int i = 1; i < n; i++) {
            switch (in.readUnsignedByte()) {
                case 1:  utf.add(in.readUTF()); break;
                case 3: case 4: case 9: case 10: case 11: case 12: case 17: case 18: skip(in, 4); break;
                case 5: case 6: skip(in, 8); i++; break;                 // long/double ocupan 2 entradas
                case 7: case 8: case 16: case 19: case 20: skip(in, 2); break;
                case 15: skip(in, 3); break;
                default: return CoreVersion.UNKNOWN;
            }
        }
        int anchor = utf.indexOf("CORE_VER"), best = -1;
        for (int i = 0; i < utf.size(); i++) {
            if (!VER.matcher(utf.get(i)).matches()) continue;
            if (best < 0 || (anchor >= 0 && Math.abs(i - anchor) < Math.abs(best - anchor))) best = i;
        }
        return best < 0 ? CoreVersion.UNKNOWN : CoreVersion.parse(utf.get(best));
    }

    private static void skip(DataInputStream in, int n) throws IOException { in.readFully(new byte[n]); }
}
