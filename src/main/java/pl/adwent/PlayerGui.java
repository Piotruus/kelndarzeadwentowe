package pl.adwent;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

/** Menu widoczne dla graczy: przegląd kalendarza, podgląd i odbiór nagrody, skrzynka nieodebranych nagród. */
public final class PlayerGui {
    private PlayerGui() {}

    // ------------------------------------------------------------ pomocnicze
    static List<Component> rewardLines(RewardManager.Reward r) {
        List<Component> l = new ArrayList<>();
        for (ItemStack it : r.items) {
            ItemMeta im = it.getItemMeta();
            Component nm = (im != null && im.hasDisplayName() && im.displayName() != null)
                    ? im.displayName() : Component.translatable(it.getType().translationKey());
            l.add(Component.text("▪ ", NamedTextColor.DARK_GRAY)
                    .append(Component.text(it.getAmount() + "x ", NamedTextColor.GOLD))
                    .append(nm.colorIfAbsent(NamedTextColor.WHITE))
                    .decoration(TextDecoration.ITALIC, false));
        }
        if (!r.commands.isEmpty()) l.add(Msg.c("<dark_gray>▪ <light_purple>+ nagroda specjalna"));
        if (l.isEmpty()) l.add(Msg.c("<dark_gray>(brak nagrody)"));
        return l;
    }

    static ItemStack named(ItemStack it, String name, List<Component> lore, boolean glint) {
        ItemMeta im = it.getItemMeta();
        im.displayName(Msg.c(name));
        im.lore(lore);
        im.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
        if (glint) im.setEnchantmentGlintOverride(true);
        it.setItemMeta(im);
        return it;
    }

    static String availText(CalendarManager m, AdventCalendar c) {
        int a = m.availableDay(c);
        if (a == 0) return "od 1 grudnia";
        if (a >= 99) return "wszystkie";
        return "dni 1–" + a;
    }

    static ItemStack dayItem(CalendarManager m, int d, CalendarManager.DayState st, RewardManager.Reward r) {
        String t = "Dzień " + d;
        List<Component> lore = new ArrayList<>();
        lore.add(Msg.c(Gui.sep()));
        if (st == CalendarManager.DayState.CLAIMED) {
            ItemStack it = r.items.isEmpty() ? new ItemStack(Material.LIME_DYE) : r.items.get(0).clone();
            it.setAmount(1);
            lore.add(Msg.c("<green>✔ Odebrane"));
            lore.addAll(rewardLines(r));
            lore.add(Msg.c(Gui.sep()));
            return named(it, Msg.g(t + " ✔", Gui.GREEN[0], Gui.GREEN[1]), lore, false);
        }
        ItemStack it;
        if (st == CalendarManager.DayState.AVAILABLE) {
            it = new ItemStack(Material.ENDER_CHEST, Math.min(64, d));
            lore.add(Msg.c("<yellow>★ Gotowe do odebrania!"));
            lore.add(Msg.c(Gui.sep()));
            lore.add(Msg.c(Gui.hint("LPM: odbierz od razu")));
            lore.add(Msg.c(Gui.hint("PPM: podgląd nagrody")));
            return named(it, Msg.g(t, Gui.GOLD[0], Gui.GOLD[1]), lore, true);
        }
        if (st == CalendarManager.DayState.FUTURE) {
            it = new ItemStack(Material.RED_STAINED_GLASS, Math.min(64, d));
            lore.add(Msg.c("<red>🔒 Odblokuje się <white>" + d + " grudnia"));
        } else if (st == CalendarManager.DayState.MISSED) {
            it = new ItemStack(Material.GRAY_STAINED_GLASS, Math.min(64, d));
            lore.add(Msg.c("<gray>Tego dnia nie można już odebrać."));
        } else {
            it = new ItemStack(Material.RED_STAINED_GLASS, Math.min(64, d));
            lore.add(Msg.c("<red>🔒 Kalendarz otworzy się <white>1 grudnia"));
        }
        lore.add(Msg.c(Gui.sep()));
        lore.add(Msg.c(Gui.hint("PPM: podgląd nagrody")));
        return named(it, Msg.g(t, "#ff6b6b", "#c44d58"), lore, false);
    }

    // ============================================================ wybór kalendarza
    public static final class Pick extends Gui.Menu {
        private final Player viewer;
        private final Map<Integer, String> slotId = new HashMap<>();

        public Pick(AdwentPlugin plugin, Player viewer) {
            super(plugin);
            this.viewer = viewer;
            inv = Bukkit.createInventory(this, 54, Msg.c(Gui.title("Wybierz kalendarz", Gui.WARM)));
            Gui.frame(inv);
            CalendarManager m = plugin.calendars();
            int i = 0;
            for (AdventCalendar c : m.all()) {
                if (!c.spawned() || i >= Gui.GRID.length) continue;
                int n = m.days(c.type), done = 0;
                for (int d = 1; d <= n; d++) if (m.state(viewer.getUniqueId(), c, d) == CalendarManager.DayState.CLAIMED) done++;
                inv.setItem(Gui.GRID[i], Gui.model(c.type.model(), Msg.g(c.title(), Gui.WARM[0], Gui.WARM[1]),
                        Gui.sep(), Gui.kv("Postęp", done + " / " + n), "<gray>" + Gui.bar(done, n),
                        Gui.kv("Świat", c.world), Gui.sep(), Gui.hint("Kliknij, aby otworzyć")));
                slotId.put(Gui.GRID[i], c.id);
                i++;
            }
            inv.setItem(49, Gui.btn(Material.OAK_DOOR, "Zamknij", Gui.RED));
        }

        @Override boolean adminOnly() { return false; }

        @Override
        void click(InventoryClickEvent e) {
            if (!top(e)) return;
            Player p = (Player) e.getWhoClicked();
            if (e.getSlot() == 49) { p.closeInventory(); return; }
            String id = slotId.get(e.getSlot());
            AdventCalendar c = id == null ? null : plugin.calendars().get(id);
            if (c != null) new Cal(plugin, c, p).open(p);
        }
    }

    // ============================================================ widok kalendarza gracza
    public static final class Cal extends Gui.Menu {
        private final AdventCalendar c;
        private final Player viewer;
        private final Map<Integer, Integer> slotDay = new HashMap<>();

        public Cal(AdwentPlugin plugin, AdventCalendar c, Player viewer) {
            super(plugin);
            this.c = c;
            this.viewer = viewer;
            inv = Bukkit.createInventory(this, 54, Msg.c(Gui.title(c.type.display, Gui.WARM)));
            render();
        }

        @Override boolean adminOnly() { return false; }

        void render() {
            Gui.frame(inv);
            slotDay.clear();
            CalendarManager m = plugin.calendars();
            UUID u = viewer.getUniqueId();
            int n = m.days(c.type), done = 0, ready = 0;
            for (int d = 1; d <= n && d <= Gui.GRID28.length; d++) {
                CalendarManager.DayState st = m.state(u, c, d);
                if (st == CalendarManager.DayState.CLAIMED) done++;
                if (st == CalendarManager.DayState.AVAILABLE) ready++;
                inv.setItem(Gui.GRID28[d - 1], dayItem(m, d, st, plugin.rewards().get(c.type, d)));
                slotDay.put(Gui.GRID28[d - 1], d);
            }
            inv.setItem(4, Gui.model(c.type.model(), Msg.g(c.title(), Gui.WARM[0], Gui.WARM[1]),
                    Gui.sep(), Gui.kv("Postęp", done + " / " + n), "<gray>" + Gui.bar(done, n),
                    Gui.kv("Do odebrania", ready > 0 ? "<yellow>" + ready : "0"),
                    Gui.kv("Dostępne", availText(m, c)), Gui.sep()));
            int pend = m.pendingCount(u);
            if (pend > 0) {
                ItemStack chest = Gui.btn(Material.CHEST, "Nieodebrane nagrody", Gui.GOLD,
                        Gui.sep(), Gui.kv("Czeka", pend + " przedm."), "<gray>Nie zmieściły się w ekwipunku.", "", Gui.hint("Kliknij, aby odebrać"));
                ItemMeta im = chest.getItemMeta();
                im.setEnchantmentGlintOverride(true);
                chest.setItemMeta(im);
                inv.setItem(48, chest);
            } else {
                inv.setItem(48, Gui.btn(Material.CHEST, "Skrzynia nagród", Gui.AQUA, "<gray>Brak nieodebranych nagród."));
            }
            inv.setItem(49, Gui.btn(Material.OAK_DOOR, "Zamknij", Gui.RED));
            inv.setItem(50, Gui.btn(Material.BOOK, "Jak to działa?", Gui.AQUA,
                    "<gray>LPM na skrzynię: <white>odbierz nagrodę",
                    "<gray>PPM: <white>podgląd nagrody",
                    "<gray>Zaległe dni możesz nadrobić<dark_gray> (jeśli włączone)."));
        }

        @Override
        void click(InventoryClickEvent e) {
            if (!top(e)) return;
            Player p = (Player) e.getWhoClicked();
            CalendarManager m = plugin.calendars();
            int s = e.getSlot();
            Integer d = slotDay.get(s);
            if (d != null) {
                CalendarManager.DayState st = m.state(p.getUniqueId(), c, d);
                if (e.isRightClick() || st != CalendarManager.DayState.AVAILABLE) {
                    new Claim(plugin, c, d, p).open(p);
                } else {
                    m.open(p, c, d, false);
                    render();
                }
                return;
            }
            if (s == 48) {
                if (m.pendingCount(p.getUniqueId()) > 0) {
                    m.claimPending(p);
                    render();
                }
            } else if (s == 49) {
                p.closeInventory();
            }
        }
    }

    // ============================================================ podgląd i odbiór nagrody
    public static final class Claim extends Gui.Menu {
        private static final int[] PREVIEW = {10, 11, 12, 13, 14, 15, 16};
        private final AdventCalendar c;
        private final int day;
        private final Player viewer;

        public Claim(AdwentPlugin plugin, AdventCalendar c, int day, Player viewer) {
            super(plugin);
            this.c = c;
            this.day = day;
            this.viewer = viewer;
            inv = Bukkit.createInventory(this, 27, Msg.c(Gui.title("Dzień " + day, Gui.GOLD)));
            render();
        }

        @Override boolean adminOnly() { return false; }

        void render() {
            Gui.frame(inv);
            for (int s : PREVIEW) inv.setItem(s, null);
            CalendarManager m = plugin.calendars();
            CalendarManager.DayState st = m.state(viewer.getUniqueId(), c, day);
            RewardManager.Reward r = plugin.rewards().get(c.type, day);
            for (int i = 0; i < r.items.size() && i < PREVIEW.length; i++) {
                ItemStack it = r.items.get(i).clone();
                ItemMeta im = it.getItemMeta();
                List<Component> lore = im.lore() != null ? new ArrayList<>(im.lore()) : new ArrayList<>();
                lore.add(Msg.c("<dark_gray>Podgląd nagrody"));
                im.lore(lore);
                it.setItemMeta(im);
                inv.setItem(PREVIEW[i], it);
            }
            if (r.items.isEmpty()) {
                inv.setItem(13, Gui.btn(Material.NETHER_STAR, "Nagroda specjalna", Gui.PURPLE, "<gray>Niespodzianka po otwarciu!"));
            }
            List<Component> lore = new ArrayList<>();
            lore.add(Msg.c(Gui.sep()));
            lore.addAll(rewardLines(r));
            lore.add(Msg.c(Gui.sep()));
            ItemStack button;
            if (st == CalendarManager.DayState.AVAILABLE) {
                lore.add(Msg.c(Gui.hint("Kliknij, aby odebrać!")));
                button = named(new ItemStack(Material.LIME_CONCRETE), Msg.g("Odbierz nagrodę!", Gui.GREEN[0], Gui.GREEN[1]), lore, true);
            } else if (st == CalendarManager.DayState.CLAIMED) {
                lore.add(Msg.c("<green>✔ Już odebrane"));
                button = named(new ItemStack(Material.GREEN_CONCRETE), Msg.g("Odebrane", Gui.GREEN[0], Gui.GREEN[1]), lore, false);
            } else if (st == CalendarManager.DayState.FUTURE) {
                lore.add(Msg.c("<red>🔒 Odblokuje się " + day + " grudnia"));
                button = named(new ItemStack(Material.RED_CONCRETE), Msg.g("Zablokowane", "#ff6b6b", "#c44d58"), lore, false);
            } else if (st == CalendarManager.DayState.MISSED) {
                lore.add(Msg.c("<gray>Tego dnia nie można już odebrać."));
                button = named(new ItemStack(Material.GRAY_CONCRETE), Msg.g("Niedostępne", "#9e9e9e", "#cfcfcf"), lore, false);
            } else {
                lore.add(Msg.c("<red>🔒 Kalendarz otworzy się 1 grudnia"));
                button = named(new ItemStack(Material.RED_CONCRETE), Msg.g("Zablokowane", "#ff6b6b", "#c44d58"), lore, false);
            }
            inv.setItem(22, button);
            inv.setItem(18, Gui.btn(Material.ARROW, "« Wróć", Gui.AQUA));
            inv.setItem(26, Gui.btn(Material.OAK_DOOR, "Zamknij", Gui.RED));
        }

        @Override
        void click(InventoryClickEvent e) {
            if (!top(e)) return;
            Player p = (Player) e.getWhoClicked();
            switch (e.getSlot()) {
                case 22 -> {
                    if (plugin.calendars().state(p.getUniqueId(), c, day) == CalendarManager.DayState.AVAILABLE) {
                        plugin.calendars().open(p, c, day, false);
                        new Cal(plugin, c, p).open(p);
                    }
                }
                case 18 -> new Cal(plugin, c, p).open(p);
                case 26 -> p.closeInventory();
                default -> {}
            }
        }
    }
}
