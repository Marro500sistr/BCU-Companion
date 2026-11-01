package companion.core;

import java.util.*;

/** JSON mínimo (Map/List/String/Number/Boolean/null) sin dependencias. */
public final class Json {
    private Json() {}

    public static int i(Object o, int def) { return o instanceof Number ? ((Number) o).intValue() : def; }
    @SuppressWarnings("unchecked")
    public static List<Object> list(Object o) { return o instanceof List ? (List<Object>) o : new ArrayList<>(); }
    @SuppressWarnings("unchecked")
    public static Map<String, Object> map(Object o) { return o instanceof Map ? (Map<String, Object>) o : new LinkedHashMap<>(); }

    public static String str(Map<String, Object> m, String k, String def) { Object o = m.get(k); return o == null ? def : o.toString(); }
    public static double num(Map<String, Object> m, String k, double def) { Object o = m.get(k); return o instanceof Number ? ((Number) o).doubleValue() : def; }
    /** Mapa a partir de pares clave, valor. */
    public static Map<String, Object> mk(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        return m;
    }
    public static List<Object> lst(Object... a) { return new ArrayList<Object>(Arrays.asList(a)); }
    /** Sub-mapa (se crea si falta). */
    public static Map<String, Object> sub(Map<String, Object> m, String k) {
        Object o = m.get(k);
        if (o instanceof Map) return map(o);
        Map<String, Object> n = new LinkedHashMap<>(); m.put(k, n); return n;
    }
    /** Lista (se crea si falta). */
    public static List<Object> jl(Map<String, Object> m, String k) {
        Object o = m.get(k);
        if (o instanceof List) return list(o);
        List<Object> n = new ArrayList<>(); m.put(k, n); return n;
    }

    public static String write(Object o) { StringBuilder sb = new StringBuilder(); w(sb, o, 0); return sb.append('\n').toString(); }

    private static void w(StringBuilder sb, Object o, int d) {
        if (o == null) sb.append("null");
        else if (o instanceof String) str(sb, (String) o);
        else if (o instanceof Number || o instanceof Boolean) sb.append(o);
        else if (o instanceof Map) {
            Map<?, ?> m = (Map<?, ?>) o;
            if (m.isEmpty()) { sb.append("{}"); return; }
            sb.append("{\n"); int n = 0;
            for (Map.Entry<?, ?> e : m.entrySet()) {
                pad(sb, d + 1); str(sb, String.valueOf(e.getKey())); sb.append(": "); w(sb, e.getValue(), d + 1);
                sb.append(++n < m.size() ? ",\n" : "\n");
            }
            pad(sb, d); sb.append('}');
        } else if (o instanceof List) {
            List<?> l = (List<?>) o;
            if (l.isEmpty()) { sb.append("[]"); return; }
            sb.append("[\n");
            for (int k = 0; k < l.size(); k++) { pad(sb, d + 1); w(sb, l.get(k), d + 1); sb.append(k + 1 < l.size() ? ",\n" : "\n"); }
            pad(sb, d); sb.append(']');
        } else str(sb, o.toString());
    }

    private static void pad(StringBuilder sb, int d) { for (int k = 0; k < d; k++) sb.append("  "); }

    private static void str(StringBuilder sb, String s) {
        sb.append('"');
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default: sb.append(c);
            }
        }
        sb.append('"');
    }

    public static Object parse(String s) { P p = new P(s); Object v = p.value(); return v; }

    private static final class P {
        final String s; int p;
        P(String s) { this.s = s; }

        void ws() { while (p < s.length() && Character.isWhitespace(s.charAt(p))) p++; }

        Object value() {
            ws();
            char c = s.charAt(p);
            if (c == '{') {
                Map<String, Object> m = new LinkedHashMap<>(); p++; ws();
                if (s.charAt(p) == '}') { p++; return m; }
                while (true) {
                    ws(); String k = string(); ws(); p++; // ':'
                    m.put(k, value()); ws();
                    if (s.charAt(p++) == '}') return m;
                }
            }
            if (c == '[') {
                List<Object> l = new ArrayList<>(); p++; ws();
                if (s.charAt(p) == ']') { p++; return l; }
                while (true) { l.add(value()); ws(); if (s.charAt(p++) == ']') return l; }
            }
            if (c == '"') return string();
            if (s.startsWith("true", p)) { p += 4; return Boolean.TRUE; }
            if (s.startsWith("false", p)) { p += 5; return Boolean.FALSE; }
            if (s.startsWith("null", p)) { p += 4; return null; }
            int st = p;
            while (p < s.length() && "+-0123456789.eE".indexOf(s.charAt(p)) >= 0) p++;
            String num = s.substring(st, p);
            if (num.indexOf('.') < 0 && num.indexOf('e') < 0 && num.indexOf('E') < 0) return Long.valueOf(num);
            return Double.valueOf(num);
        }

        String string() {
            StringBuilder sb = new StringBuilder(); p++;
            while (s.charAt(p) != '"') {
                char c = s.charAt(p++);
                if (c == '\\') {
                    char e = s.charAt(p++);
                    switch (e) {
                        case 'n': sb.append('\n'); break;
                        case 'r': sb.append('\r'); break;
                        case 't': sb.append('\t'); break;
                        case 'u': sb.append((char) Integer.parseInt(s.substring(p, p + 4), 16)); p += 4; break;
                        default: sb.append(e);
                    }
                } else sb.append(c);
            }
            p++;
            return sb.toString();
        }
    }
}
