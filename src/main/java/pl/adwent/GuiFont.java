package pl.adwent;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

/**
 * Tła okien rysowane czcionką z paczki zasobów (assets/adwent/font/gui.json).
 * Tytuł okna = glify wielkich obrazków, poprzesuwane znakami o ujemnej szerokości.
 * Wymiary muszą zgadzać się z tools/gui_art.py.
 */
public final class GuiFont {
    public static final Key FONT = Key.key("adwent", "gui");

    private static final char SMALL = '\uE000', LARGE = '\uE001', HUGE_L = '\uE002', HUGE_C = '\uE003', HUGE_R = '\uE004';
    private static final char CLAIM_S = '\uE010', CLAIM_L = '\uE011', CLAIM_H = '\uE012';

    private GuiFont() {}

    /** Znaki przesuwające kursor o px pikseli (ujemne = w lewo). */
    static String shift(int px) {
        StringBuilder sb = new StringBuilder();
        int n = Math.abs(px);
        char base = px < 0 ? '\uE100' : '\uE200';
        for (int i = 0; i < 10; i++) if ((n & (1 << i)) != 0) sb.append((char) (base + i));
        return sb.toString();
    }

    private static Component glyphs(String s) {
        return Component.text(s).font(FONT).color(NamedTextColor.WHITE);
    }

    /** Tytuł (tło) okna kalendarza. Tytuł zaczyna się 8 px od lewej krawędzi okna. */
    public static Component calendar(CalendarType t) {
        return switch (t) {
            case SMALL -> glyphs(shift(-8) + SMALL);
            case LARGE -> glyphs(shift(-8) + LARGE);
            case HUGE -> glyphs(shift(-104) + HUGE_L + shift(-1) + HUGE_C + shift(-1) + HUGE_R);
        };
    }

    /** Tytuł (tło) okna odbioru nagrody. */
    public static Component claim(CalendarType t) {
        return switch (t) {
            case SMALL -> glyphs(shift(-8) + CLAIM_S);
            case LARGE -> glyphs(shift(-8) + CLAIM_L);
            case HUGE -> glyphs(shift(-8) + CLAIM_H);
        };
    }
}
