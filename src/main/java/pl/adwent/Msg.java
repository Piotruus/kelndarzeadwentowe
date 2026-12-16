package pl.adwent;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class Msg {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    public static final String PREFIX = "<gradient:#ff4d4d:#ffd166><bold>Adwent</bold></gradient> <dark_gray>»</dark_gray> ";

    public static final String BAR = "<gradient:#ff4d4d:#ffd166>━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━</gradient>";
    public static final String OPEN_BTN = "<click:run_command:/kalendarz><hover:show_text:'<gray>Kliknij, aby otworzyć kalendarz'>"
            + "<gradient:#ffd166:#ff9f43><bold>[ OTWÓRZ KALENDARZ ]</bold></gradient></hover></click>";

    private Msg() {}

    /** Ramka z gradientowymi liniami u góry i na dole. */
    public static void box(CommandSender to, String... lines) {
        to.sendMessage(MM.deserialize(BAR));
        for (String l : lines) to.sendMessage(MM.deserialize(l));
        to.sendMessage(MM.deserialize(BAR));
    }

    public static void bar(Player p, String mini) {
        p.sendActionBar(MM.deserialize(mini));
    }

    public static Component c(String s) {
        return MM.deserialize(s).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public static void send(CommandSender to, String s) {
        to.sendMessage(MM.deserialize(PREFIX + "<gray>" + s));
    }

    public static String esc(String s) {
        return MM.escapeTags(s);
    }

    /** Pogrubiony tekst z gradientem (MiniMessage). */
    public static String g(String text, String from, String to) {
        return "<gradient:" + from + ":" + to + "><bold>" + text + "</bold></gradient>";
    }

    /** Zwykły (niepogrubiony) gradient. */
    public static String gl(String text, String from, String to) {
        return "<gradient:" + from + ":" + to + ">" + text + "</gradient>";
    }
}
