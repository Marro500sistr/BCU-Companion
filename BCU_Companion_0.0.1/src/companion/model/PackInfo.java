package companion.model;

import java.util.*;

/** Contenido de un pack de BCU tal como lo ve el Companion: pack → mapas (StageMap) → stages. Datos puros. */
public class PackInfo {
    public static class Stage {
        public final int index; public final String name;
        public Stage(int index, String name) { this.index = index; this.name = name; }
        @Override public String toString() { return index + " · " + name; }
    }

    public static class Map {
        public final int index; public final String name;
        public final List<Stage> stages = new ArrayList<>();
        public Map(int index, String name) { this.index = index; this.name = name; }
        @Override public String toString() { return index + " · " + name; }
    }

    public final String id;                      // id del pack (carpeta en workspace/ o nombre del .pack.bcuzip)
    public String name;                          // nombre legible (desc.names)
    public boolean readable = true;              // false = .pack.bcuzip cifrado: solo se conoce el id
    public CoreVersion core = CoreVersion.UNKNOWN; // core de BCU con el que se creó el pack (desc.BCU_VERSION)
    public final List<Map> maps = new ArrayList<>();

    public PackInfo(String id) { this.id = id; this.name = id; }

    /** Referencia que entiende BCU / CompanionLauncher: pack/mapa-stage. */
    public static String ref(String packId, int map, int stage) { return packId + "/" + map + "-" + stage; }

    public Stage find(int map, int stage) {
        for (Map m : maps) if (m.index == map) for (Stage s : m.stages) if (s.index == stage) return s;
        return null;
    }

    public int stageCount() { int n = 0; for (Map m : maps) n += m.stages.size(); return n; }

    @Override public String toString() { return name.equals(id) ? id : name + " (" + id + ")"; }
}
