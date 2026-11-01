package companion.model;

/**
 * Tipos de premio que ofrece el desplegable del editor. XP y Cat Food son monedas con id fijo
 * (reward_type=currency, reward_id=xp|cat_food), así el usuario no tiene que escribir el id a mano.
 */
public enum RewardKind {
    XP("XP", "currency", "xp"),
    CAT_FOOD("Cat Food", "currency", "cat_food"),
    UNIT("Gato (unit_unlock)", "unit_unlock", null),
    TICKET("Ticket de gacha", "gacha_ticket", null),
    ITEM("Item de batalla", "battle_item", null),
    MATERIAL("Material de evolución", "material", null),
    OTHER("Otro (currency)", "currency", null);

    public final String label, type, fixedId;
    RewardKind(String label, String type, String fixedId) { this.label = label; this.type = type; this.fixedId = fixedId; }

    /** true = el id lo fija el tipo (XP / Cat Food) y no se edita. */
    public boolean hasFixedId() { return fixedId != null; }

    public static RewardKind of(String type, String id) {
        if ("unit_unlock".equals(type)) return UNIT;
        if ("gacha_ticket".equals(type)) return TICKET;
        if ("battle_item".equals(type)) return ITEM;
        if ("material".equals(type)) return MATERIAL;
        if ("xp".equals(id)) return XP;
        if ("cat_food".equals(id)) return CAT_FOOD;
        return OTHER;
    }

    public static RewardKind byLabel(String label) {
        for (RewardKind k : values()) if (k.label.equals(label)) return k;
        return OTHER;
    }

    public static String[] labels() {
        String[] l = new String[values().length];
        for (int i = 0; i < l.length; i++) l[i] = values()[i].label;
        return l;
    }
}
