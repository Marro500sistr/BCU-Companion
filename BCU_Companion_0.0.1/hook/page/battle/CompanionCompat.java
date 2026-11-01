package page.battle;

import common.battle.BasisLU;
import common.battle.BattleField;
import common.util.stage.Stage;
import page.MainPage;

import java.lang.reflect.*;
import java.util.*;

/**
 * Única capa que toca partes de BCU que cambian entre versiones (constructores, nombres y tipos de campos,
 * métodos que no existen en cores antiguos). Todo se resuelve por reflexión en tiempo de ejecución, así el mismo
 * BCUHook.jar abre el stage con cualquier BCU-*.jar sin NoSuchMethodError / NoSuchFieldError.
 */
final class CompanionCompat {
    private CompanionCompat() {}

    interface Step { void run() throws Exception; }

    /** Ejecuta un paso opcional: si la API no existe en este BCU, avisa y sigue (degrada en vez de cerrar). */
    static boolean optional(String what, Step s) {
        try { s.run(); return true; }
        catch (Exception | LinkageError e) {
            System.err.println("Companion: " + what + " no disponible en este BCU (" + e + "); se omite.");
            return false;
        }
    }

    // ---- página de batalla ----

    /** BattleInfoPage(back, stage, star, lineup, ints...): el constructor es protected y su firma varía; se empareja por tipos. */
    static BattleInfoPage newBattlePage(Stage st, int star, BasisLU lu) throws Exception {
        List<Object> pool = new ArrayList<>(Arrays.asList(new MainPage(), st, star, lu, new int[1]));
        Constructor<?>[] cs = BattleInfoPage.class.getDeclaredConstructors();
        Arrays.sort(cs, (a, b) -> Integer.compare(b.getParameterCount(), a.getParameterCount()));
        for (Constructor<?> c : cs) {
            Object[] args = match(c.getParameterTypes(), pool);
            if (args == null) continue;
            c.setAccessible(true);
            return (BattleInfoPage) c.newInstance(args);
        }
        throw new NoSuchMethodException("BattleInfoPage: ningún constructor compatible con (page, stage, star, lineup, ints)");
    }

    private static Object[] match(Class<?>[] types, List<Object> pool) {
        Object[] out = new Object[types.length];
        boolean[] used = new boolean[pool.size()];
        for (int i = 0; i < types.length; i++) {
            Class<?> t = wrap(types[i]);
            int k = -1;
            for (int j = 0; j < pool.size(); j++) if (!used[j] && t.isInstance(pool.get(j))) { k = j; break; }
            if (k < 0) return null;
            used[k] = true; out[i] = pool.get(k);
        }
        return out;
    }

    private static Class<?> wrap(Class<?> c) {
        if (!c.isPrimitive()) return c;
        if (c == int.class) return Integer.class;
        if (c == long.class) return Long.class;
        if (c == boolean.class) return Boolean.class;
        if (c == float.class) return Float.class;
        if (c == double.class) return Double.class;
        return c;
    }

    // ---- estado de la batalla ----

    /** El BattleField de la página, buscado por tipo (el campo se llama "basis" solo en algunas versiones). */
    static BattleField battleOf(Object page) throws Exception {
        for (Class<?> c = page.getClass(); c != null; c = c.getSuperclass())
            for (Field f : c.getDeclaredFields())
                if (BattleField.class.isAssignableFrom(f.getType())) { f.setAccessible(true); return (BattleField) f.get(page); }
        throw new NoSuchFieldException("BattleField en " + page.getClass().getName());
    }

    /** bf.sb (StageBasis) o null si la batalla aún no empezó. */
    static Object stageBasis(BattleField bf) throws Exception {
        for (Field f : bf.getClass().getFields())
            if (f.getType().getSimpleName().equals("StageBasis")) return f.get(bf);
        return null;
    }

    /** true mientras la batalla sigue: StageBasis.isActive() si existe; si no, ambas bases con vida. */
    static boolean running(Object sb) throws Exception {
        try {
            Method m = sb.getClass().getMethod("isActive");
            return (Boolean) m.invoke(sb);
        } catch (NoSuchMethodException e) {
            return baseHealth(sb, "ebase") > 0 && baseHealth(sb, "ubase") > 0;
        }
    }

    static boolean playerLost(Object sb) throws Exception { return baseHealth(sb, "ubase") <= 0; }

    /** health es int en cores antiguos y long en los nuevos: se lee como Number. */
    private static long baseHealth(Object sb, String baseField) throws Exception {
        Object base = sb.getClass().getField(baseField).get(sb);
        return ((Number) base.getClass().getField("health").get(base)).longValue();
    }
}
