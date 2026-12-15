package pl.adwent;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.stream.Collectors;

public final class AdwentCommand implements CommandExecutor, TabCompleter {
    private static final List<String> SUBS = List.of("admin", "menu", "odbierz", "place", "give", "list", "clone", "remove", "tp", "scale", "rotate", "move",
            "type", "label", "mode", "day", "reset", "open", "reward", "pack", "reload", "help");
    private final AdwentPlugin plugin;

    public AdwentCommand(AdwentPlugin plugin) {
        this.plugin = plugin;
    }

    private CalendarManager m() { return plugin.calendars(); }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        boolean admin = s.hasPermission("adwent.admin");
        if (cmd.getName().equalsIgnoreCase("kalendarz")) {
            if (!(s instanceof Player pk)) { Msg.send(s, "Tylko dla graczy."); return true; }
            if (a.length > 0 && (a[0].equalsIgnoreCase("odbierz") || a[0].equalsIgnoreCase("claim"))) m().claimPending(pk);
            else m().openFor(pk);
            return true;
        }
        if (a.length == 0) {
            if (admin && s instanceof Player p) new Gui.Main(plugin, 0).open(p);
            else if (s instanceof Player pl) m().openFor(pl);
            else help(s);
            return true;
        }
        String sub = a[0].toLowerCase(Locale.ROOT);
        if (sub.equals("help")) { help(s); return true; }
        if (sub.equals("menu") || sub.equals("gui")) {
            if (s instanceof Player pm) m().openFor(pm);
            return true;
        }
        if (sub.equals("odbierz") || sub.equals("claim")) {
            if (s instanceof Player pc) m().claimPending(pc);
            return true;
        }
        if (sub.equals("pack")) {
            Player t = (a.length > 1 && admin) ? Bukkit.getPlayerExact(a[1]) : (s instanceof Player pp ? pp : null);
            if (t == null) { Msg.send(s, "<red>Podaj gracza online."); return true; }
            if (!plugin.pack().send(t)) Msg.send(s, "<red>Paczka nie jest skonfigurowana (resource-pack.url lub self-host w config.yml).");
            else Msg.send(s, "<green>Wysłano paczkę do " + Msg.esc(t.getName()));
            return true;
        }
        if (!admin) { Msg.send(s, "<red>Nie masz uprawnień."); return true; }

        switch (sub) {
            case "admin", "panel" -> {
                if (s instanceof Player p) new Gui.Main(plugin, 0).open(p);
                else Msg.send(s, "Tylko dla graczy.");
            }
            case "place" -> {
                if (!(s instanceof Player p)) { Msg.send(s, "Tylko dla graczy."); return true; }
                if (a.length < 2) { Msg.send(s, "Użycie: <white>/adwent place <small|large|huge> [nazwa]"); return true; }
                CalendarType t = CalendarType.parse(a[1]);
                if (t == null) { Msg.send(s, "<red>Typ: small, large lub huge."); return true; }
                AdventCalendar c = m().placeInFront(p, t, a.length > 2 ? a[2] : null);
                Msg.send(s, "Postawiono <gold>" + t.display + "</gold>, id: <white>" + c.id);
            }
            case "give" -> {
                if (a.length < 2) { Msg.send(s, "Użycie: <white>/adwent give <small|large|huge> [gracz]"); return true; }
                CalendarType t = CalendarType.parse(a[1]);
                Player target = a.length > 2 ? Bukkit.getPlayerExact(a[2]) : (s instanceof Player p ? p : null);
                if (t == null || target == null) { Msg.send(s, "<red>Zły typ lub gracz."); return true; }
                target.getInventory().addItem(m().placeItem(t));
                Msg.send(s, "<green>Dano przedmiot <gold>" + t.display);
            }
            case "list" -> {
                if (m().all().isEmpty()) { Msg.send(s, "Brak kalendarzy."); return true; }
                for (AdventCalendar c : m().all())
                    Msg.send(s, "<white>" + c.id + "</white> - " + c.type.display + " <dark_gray>@ " + c.world + " " + (int) c.x + "," + (int) c.y + "," + (int) c.z
                            + " <gray>skala " + Gui.f(c.scale) + (c.spawned() ? "" : " <red>[nieaktywny]"));
            }
            case "clone" -> {
                if (!(s instanceof Player p)) return true;
                AdventCalendar c = cal(s, a, 1); if (c == null) return true;
                AdventCalendar copy = m().duplicate(c, p.getLocation());
                Msg.send(s, "<green>Utworzono kopię: <white>" + copy.id);
            }
            case "remove" -> {
                AdventCalendar c = cal(s, a, 1); if (c == null) return true;
                m().delete(c);
                Msg.send(s, "<green>Usunięto <white>" + c.id);
            }
            case "tp" -> {
                if (!(s instanceof Player p)) return true;
                AdventCalendar c = cal(s, a, 1); if (c == null) return true;
                Location l = m().frontLocation(c);
                if (l == null) { Msg.send(s, "<red>Świat niezaładowany."); return true; }
                p.teleport(l);
            }
            case "scale" -> {
                AdventCalendar c = cal(s, a, 1); if (c == null) return true;
                if (a.length < 3) { Msg.send(s, "Użycie: <white>/adwent scale <id> <liczba>"); return true; }
                try {
                    m().setScale(c, Double.parseDouble(a[2].replace(',', '.')));
                    Msg.send(s, "<green>Skala: <white>" + Gui.f(c.scale));
                } catch (NumberFormatException ex) { Msg.send(s, "<red>To nie jest liczba."); }
            }
            case "rotate" -> {
                AdventCalendar c = cal(s, a, 1); if (c == null) return true;
                float deg = 90f;
                try { if (a.length > 2) deg = Float.parseFloat(a[2]); } catch (NumberFormatException ignored) {}
                m().setYaw(c, c.yaw + deg);
                Msg.send(s, "<green>Obrót: <white>" + (int) c.yaw + "°");
            }
            case "move" -> {
                if (!(s instanceof Player p)) return true;
                AdventCalendar c = cal(s, a, 1); if (c == null) return true;
                m().moveTo(c, p.getLocation());
                Msg.send(s, "<green>Przeniesiono do Twojej pozycji.");
            }
            case "type" -> {
                AdventCalendar c = cal(s, a, 1); if (c == null) return true;
                CalendarType t = a.length > 2 ? CalendarType.parse(a[2]) : null;
                if (t == null) { Msg.send(s, "Użycie: <white>/adwent type <id> <small|large|huge>"); return true; }
                m().setType(c, t);
                Msg.send(s, "<green>Typ: <white>" + t.display);
            }
            case "label" -> {
                AdventCalendar c = cal(s, a, 1); if (c == null) return true;
                String txt = a.length > 2 ? String.join(" ", Arrays.copyOfRange(a, 2, a.length)) : "off";
                c.label = txt.equalsIgnoreCase("off") ? null : txt;
                m().rebuild(c);
                Msg.send(s, "<green>Ustawiono napis.");
            }
            case "mode" -> {
                AdventCalendar c = cal(s, a, 1); if (c == null) return true;
                if (a.length < 3) { Msg.send(s, "Użycie: <white>/adwent mode <id> <date|free>"); return true; }
                c.mode = a[2].equalsIgnoreCase("free") ? AdventCalendar.UnlockMode.FREE : AdventCalendar.UnlockMode.DATE;
                m().saveSoon();
                Msg.send(s, "<green>Tryb: <white>" + c.mode.display);
            }
            case "day" -> {
                AdventCalendar c = cal(s, a, 1); if (c == null) return true;
                try {
                    c.simulatedDay = Math.max(0, Math.min(31, Integer.parseInt(a[2])));
                    m().saveSoon();
                    Msg.send(s, "<green>Symulowany dzień: <white>" + (c.simulatedDay == 0 ? "wyłączony" : c.simulatedDay));
                } catch (Exception ex) { Msg.send(s, "Użycie: <white>/adwent day <id> <0-31>"); }
            }
            case "reset" -> {
                AdventCalendar c = cal(s, a, 1); if (c == null) return true;
                if (a.length > 2) {
                    @SuppressWarnings("deprecation") org.bukkit.OfflinePlayer op = Bukkit.getOfflinePlayer(a[2]);
                    m().resetProgress(c, op.getUniqueId());
                    Msg.send(s, "<green>Zresetowano postęp gracza <white>" + Msg.esc(a[2]));
                } else {
                    m().resetProgress(c, null);
                    Msg.send(s, "<green>Zresetowano postęp wszystkich graczy.");
                }
            }
            case "open" -> {
                AdventCalendar c = cal(s, a, 1); if (c == null) return true;
                Player t = a.length > 3 ? Bukkit.getPlayerExact(a[3]) : (s instanceof Player p ? p : null);
                try {
                    int day = Integer.parseInt(a[2]);
                    if (t == null) { Msg.send(s, "<red>Gracz offline."); return true; }
                    m().open(t, c, day, true);
                } catch (Exception ex) { Msg.send(s, "Użycie: <white>/adwent open <id> <dzień> [gracz]"); }
            }
            case "reward" -> reward(s, a);
            case "reload" -> {
                plugin.reloadAll();
                Msg.send(s, "<green>Przeładowano.");
            }
            default -> help(s);
        }
        return true;
    }

    private void reward(CommandSender s, String[] a) {
        // /adwent reward <typ> <dzień> <gui|addcmd|clearcmds|setmsg|reset|info> ...
        if (a.length < 4) {
            Msg.send(s, "Użycie: <white>/adwent reward <small|large|huge> <dzień> <gui|addcmd <komenda>|clearcmds|setmsg <tekst>|reset|info>");
            return;
        }
        CalendarType t = CalendarType.parse(a[1]);
        int day;
        try { day = Integer.parseInt(a[2]); } catch (NumberFormatException e) { day = -1; }
        if (t == null || day < 1 || day > m().days(t)) { Msg.send(s, "<red>Zły typ lub dzień."); return; }
        RewardManager.Reward r = plugin.rewards().get(t, day);
        switch (a[3].toLowerCase(Locale.ROOT)) {
            case "gui" -> {
                if (s instanceof Player p) new Gui.RewardEdit(plugin, t, day).open(p);
            }
            case "addcmd" -> {
                if (a.length < 5) { Msg.send(s, "Podaj komendę."); return; }
                String c = String.join(" ", Arrays.copyOfRange(a, 4, a.length));
                r.commands.add(c.startsWith("/") ? c.substring(1) : c);
                plugin.rewards().set(t, day, r.items, r.commands, r.message);
                Msg.send(s, "<green>Dodano komendę.");
            }
            case "clearcmds" -> {
                plugin.rewards().set(t, day, r.items, new ArrayList<>(), r.message);
                Msg.send(s, "<green>Wyczyszczono komendy.");
            }
            case "setmsg" -> {
                String msg = a.length > 4 ? String.join(" ", Arrays.copyOfRange(a, 4, a.length)) : null;
                plugin.rewards().set(t, day, r.items, r.commands, msg);
                Msg.send(s, "<green>Ustawiono wiadomość.");
            }
            case "reset" -> {
                plugin.rewards().reset(t, day);
                Msg.send(s, "<green>Przywrócono domyślną nagrodę.");
            }
            case "info" -> {
                Msg.send(s, "Przedmioty: <white>" + r.items.size() + "</white>, komendy: <white>" + r.commands.size() + "</white>, własna: " + r.custom);
                for (String c : r.commands) Msg.send(s, "<dark_gray>- <white>/" + Msg.esc(c));
            }
            default -> Msg.send(s, "<red>Nieznana opcja.");
        }
    }

    private AdventCalendar cal(CommandSender s, String[] a, int idx) {
        if (a.length <= idx) { Msg.send(s, "<red>Podaj id kalendarza (<white>/adwent list</white>)."); return null; }
        AdventCalendar c = m().get(a[idx]);
        if (c == null) Msg.send(s, "<red>Nie ma kalendarza o id <white>" + Msg.esc(a[idx]));
        return c;
    }

    private void help(CommandSender s) {
        Msg.send(s, "<gold><bold>Kalendarze adwentowe</bold></gold>");
        if (!s.hasPermission("adwent.admin")) {
            Msg.send(s, "<white>/kalendarz</white> - twój kalendarz i nagrody");
            Msg.send(s, "<white>/kalendarz odbierz</white> - odbierz nagrody, które nie zmieściły się w ekwipunku");
            Msg.send(s, "<white>/adwent pack</white> - pobierz paczkę z teksturami");
            return;
        }
        String[] l = {
                "/adwent <dark_gray>- otwiera panel admina",
                "/adwent place <small|large|huge> [nazwa] <dark_gray>- postaw przed sobą",
                "/adwent give <typ> [gracz] <dark_gray>- przedmiot do stawiania (PPM na blok)",
                "/adwent list | clone <id> | remove <id> | tp <id> | move <id>",
                "/adwent scale <id> <liczba> <dark_gray>- powiększanie/zmniejszanie",
                "/adwent rotate <id> [stopnie] | type <id> <typ> | label <id> <tekst>",
                "/adwent mode <id> <date|free> | day <id> <0-31> <dark_gray>- tryb i symulacja dnia",
                "/adwent reset <id> [gracz] | open <id> <dzień> [gracz]",
                "/adwent reward <typ> <dzień> <gui|addcmd|clearcmds|setmsg|reset|info>",
                "/adwent menu | odbierz <dark_gray>- widok gracza i nieodebrane nagrody",
                "/adwent pack [gracz] | reload"};
        for (String x : l) Msg.send(s, "<white>" + x);
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        if (cmd.getName().equalsIgnoreCase("kalendarz")) return a.length == 1 ? filter(List.of("odbierz"), a[0]) : List.of();
        if (!s.hasPermission("adwent.admin")) return a.length == 1 ? filter(List.of("pack", "help", "menu", "odbierz"), a[0]) : List.of();
        if (a.length == 1) return filter(SUBS, a[0]);
        String sub = a[0].toLowerCase(Locale.ROOT);
        List<String> types = List.of("small", "large", "huge");
        if (a.length == 2) {
            switch (sub) {
                case "place", "give", "reward" -> { return filter(types, a[1]); }
                case "remove", "clone", "tp", "scale", "rotate", "move", "type", "label", "mode", "day", "reset", "open" -> { return filter(m().ids(), a[1]); }
                case "pack" -> { return null; }
                default -> { return List.of(); }
            }
        }
        if (a.length == 3) {
            switch (sub) {
                case "type" -> { return filter(types, a[2]); }
                case "mode" -> { return filter(List.of("date", "free"), a[2]); }
                case "give", "reset" -> { return null; }
                case "reward" -> { return filter(List.of("1", "2", "3", "12", "24"), a[2]); }
                default -> { return List.of(); }
            }
        }
        if (a.length == 4 && sub.equals("reward")) return filter(List.of("gui", "addcmd", "clearcmds", "setmsg", "reset", "info"), a[3]);
        return List.of();
    }

    private static List<String> filter(List<String> src, String pre) {
        String p = pre.toLowerCase(Locale.ROOT);
        return src.stream().filter(x -> x.toLowerCase(Locale.ROOT).startsWith(p)).collect(Collectors.toList());
    }
}
