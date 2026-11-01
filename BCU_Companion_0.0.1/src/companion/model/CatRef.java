package companion.model;

/** Referencia estilo BCU: pack/unidad-forma, ej. 000000/267-0. */
public final class CatRef {
    public final String pack;
    public final int unit, form;

    public CatRef(String pack, int unit, int form) { this.pack = pack; this.unit = unit; this.form = form; }

    public static CatRef parse(String s) {
        s = s.trim();
        int sl = s.indexOf('/'), da = s.indexOf('-', sl + 1);
        String pack = sl < 0 ? "000000" : s.substring(0, sl);
        int u = Integer.parseInt(s.substring(sl + 1, da < 0 ? s.length() : da));
        int f = da < 0 ? 0 : Integer.parseInt(s.substring(da + 1));
        return new CatRef(pack, u, f);
    }

    /** Clave normalizada ("000000/001-0" -> "000000/1"); si no se puede interpretar se deja igual. */
    public static String norm(String s) {
        try { return s == null ? s : parse(s).key(); } catch (RuntimeException e) { return s; }
    }

    /** Clave de unidad (sin forma): lo que BCU llama Unit.id, ej. 000000/267. */
    public String key() { return pack + "/" + unit; }

    @Override public String toString() { return pack + "/" + unit + "-" + form; }
    @Override public boolean equals(Object o) { return o instanceof CatRef && o.toString().equals(toString()); }
    @Override public int hashCode() { return toString().hashCode(); }
}
