package companion.core;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Map;

/** Ajustes del Companion (game_data/settings.json). Por ahora: carpeta de BCU elegida a mano. */
public final class Settings {
    private final File file;
    private final Map<String, Object> data;

    public Settings(File root) {
        file = new File(root, "settings.json");
        Map<String, Object> m;
        try { m = file.isFile() ? Json.map(Json.parse(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8))) : Json.mk(); }
        catch (Exception e) { m = Json.mk(); }
        data = m;
    }

    /** Carpeta de BCU elegida por el usuario, o null. */
    public File bcuDir() {
        String s = Json.str(data, "bcu_dir", "");
        return s.isEmpty() ? null : new File(s);
    }

    /** Botones de prueba (p. ej. "+10" en Storage). Activados por defecto. */
    public boolean testTools() { return !Boolean.FALSE.equals(data.get("test_tools")); }

    public void setTestTools(boolean on) { data.put("test_tools", on); store(); }

    public void setBcuDir(File dir) {
        data.put("bcu_dir", dir == null ? "" : dir.getAbsolutePath());
        store();
    }

    private void store() {
        try {
            file.getParentFile().mkdirs();
            Files.write(file.toPath(), Json.write(data).getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) { e.printStackTrace(); }
    }
}
