package pl.adwent;

public enum CalendarType {
    SMALL("Mały Kalendarz Adwentowy", "small", 1.0, 12, 4),
    LARGE("Duży Kalendarz Adwentowy", "large", 1.8, 24, 6),
    HUGE("Ogromny Kalendarz Adwentowy", "huge", 3.0, 24, 6);

    public final String display;
    public final String key;
    public final double defScale;
    public final int defDays;
    public final int defCols;

    CalendarType(String display, String key, double defScale, int defDays, int defCols) {
        this.display = display;
        this.key = key;
        this.defScale = defScale;
        this.defDays = defDays;
        this.defCols = defCols;
    }

    /** Model z paczki zasobów (namespace:id) */
    public String model() {
        return "adwent:house_" + key;
    }

    public CalendarType next() {
        CalendarType[] v = values();
        return v[(ordinal() + 1) % v.length];
    }

    public static CalendarType parse(String s) {
        if (s == null) return LARGE;
        String t = s.toLowerCase();
        for (CalendarType c : values()) {
            if (c.name().equalsIgnoreCase(t) || c.key.equals(t)) return c;
        }
        if (t.startsWith("ma")) return SMALL;
        if (t.startsWith("du")) return LARGE;
        if (t.startsWith("og")) return HUGE;
        return null;
    }
}
