package pl.adwent;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.*;

/** Wszystkie menu panelu administracyjnego (świąteczny motyw + gradienty). */
public final class Gui {
    private Gui() {}

    // ============================================================ paleta
    static final String[] WARM = {"#ff4d4d", "#ffd166"};   // główny
    static final String[] GREEN = {"#11998e", "#38ef7d"};
    static final String[] RED = {"#ff0844", "#ffb199"};
    static final String[] GOLD = {"#f7971e", "#ffd200"};
    static final String[] PURPLE = {"#8e2de2", "#e0a3ff"};
    static final String[] AQUA = {"#00c6ff", "#7af2d0"};
    static final String[] PINK = {"#ff6a95", "#ffc3a0"};

    static final int[] GRID = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};
    static final int[] GRID28 = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43};

    static String pname(UUID u) {
        String n = Bukkit.getOfflinePlayer(u).getName();
        return n == null ? u.toString().substring(0, 8) : n;
    }

    // ============================================================ pomocnicze
    static ItemStack item(Material m, String name, String... lore) {
        ItemStack i = new ItemStack(m);
        ItemMeta im = i.getItemMeta();
        im.displayName(Msg.c(name));
        if (lore.length > 0) im.lore(Arrays.stream(lore).map(Msg::c).toList());
        im.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
        i.setItemMeta(im);
        return i;
    }

    /** Przycisk z gradientową, pogrubioną nazwą. */
    static ItemStack btn(Material m, String name, String[] grad, String... lore) {
        return item(m, Msg.g(name, grad[0], grad[1]), lore);
    }

    static ItemStack model(String model, String name, String... lore) {
        ItemStack i = item(Material.PAPER, name, lore);
        ItemMeta im = i.getItemMeta();
        NamespacedKey k = NamespacedKey.fromString(model);
        if (k != null) im.setItemModel(k);
        i.setItemMeta(im);
        return i;
    }

    static ItemStack pane(Material m) {
        ItemStack i = new ItemStack(m);
        ItemMeta im = i.getItemMeta();
        im.setHideTooltip(true);
        i.setItemMeta(im);
        return i;
    }

    static String kv(String k, String v) {
        return "<dark_gray>▪ <gray>" + k + ": <white>" + v;
    }

    static String hint(String t) {
        return "<gradient:#ffd166:#ff9f43>▶ " + t + "</gradient>";
    }

    static String sep() {
        return "<dark_gray><strikethrough>                    ";
    }

    static String title(String t, String[] g) {
        return Msg.g(t, g[0], g[1]);
    }

    /** Świąteczna ramka: czerwono-białe góra, zielono-białe dół, ciemne boki. */
    static void frame(Inventory inv) {
        int n = inv.getSize();
        for (int i = 0; i < n; i++) inv.setItem(i, pane(Material.BLACK_STAINED_GLASS_PANE));
        for (int c = 0; c < 9; c++) {
            inv.setItem(c, pane(c % 2 == 0 ? Material.RED_STAINED_GLASS_PANE : Material.WHITE_STAINED_GLASS_PANE));
            inv.setItem(n - 9 + c, pane(c % 2 == 0 ? Material.LIME_STAINED_GLASS_PANE : Material.WHITE_STAINED_GLASS_PANE));
        }
    }

    static String f(double d) {
        return String.format(Locale.US, "%.2f", d);
    }

    static String bar(int value, int max) {
        int total = 10, on = max <= 0 ? 0 : Math.min(total, (int) Math.round(total * value / (double) max));
        return "<green>" + "█".repeat(on) + "<dark_gray>" + "█".repeat(total - on);
    }

    // ============================================================ baza
    public abstract static class Menu implements InventoryHolder {
        protected final AdwentPlugin plugin;
        protected Inventory inv;

        protected Menu(AdwentPlugin plugin) {
            this.plugin = plugin;
        }

        abstract void click(InventoryClickEvent e);

        void drag(InventoryDragEvent e) {
            e.setCancelled(true);
        }

        void close(InventoryCloseEvent e) {}

        /** Menu administracyjne wymaga adwent.admin; menu graczy nadpisuje na false. */
        boolean adminOnly() {
            return true;
        }

        @Override
        public Inventory getInventory() {
            return inv;
        }

        public void open(Player p) {
            p.openInventory(inv);
        }

        /** Anuluje klik; zwraca true tylko gdy kliknięto w górny ekwipunek tego menu. */
        protected boolean top(InventoryClickEvent e) {
            e.setCancelled(true);
            return e.getClickedInventory() == inv;
        }
    }

    // ============================================================ MENU GŁÓWNE
    public static final class Main extends Menu {
        private static final int[] LIST = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};
        private int page;
        private final Map<Integer, String> slotId = new HashMap<>();

        public Main(AdwentPlugin plugin, int page) {
            super(plugin);
            this.page = page;
            inv = Bukkit.createInventory(this, 54, Msg.c(title("❄ Panel Adwentowy ❄", WARM)));
            render();
        }

        void render() {
            frame(inv);
            slotId.clear();
            for (int s : LIST) inv.setItem(s, null);
            List<AdventCalendar> list = new ArrayList<>(plugin.calendars().all());
            int per = LIST.length;
            int pages = Math.max(1, (int) Math.ceil(list.size() / (double) per));
            page = Math.max(0, Math.min(page, pages - 1));
            for (int i = 0; i < per; i++) {
                int idx = page * per + i;
                if (idx >= list.size()) break;
                AdventCalendar c = list.get(idx);
                inv.setItem(LIST[i], icon(c));
                slotId.put(LIST[i], c.id);
            }
            inv.setItem(4, btn(Material.NETHER_STAR, "Panel Adwentowy", WARM,
                    sep(), kv("Kalendarzy", String.valueOf(list.size())),
                    kv("Graczy online", String.valueOf(Bukkit.getOnlinePlayers().size())),
                    kv("Otwarć łącznie", String.valueOf(list.stream().mapToInt(AdventCalendar::openedCount).sum())), sep(),
                    "<gray>Zarządzaj kalendarzami, nagrodami", "<gray>i ustawieniami w jednym miejscu."));
            if (list.isEmpty()) {
                inv.setItem(22, btn(Material.BARRIER, "Brak kalendarzy", RED,
                        "<gray>Postaw pierwszy przyciskami", "<gray>na dole (rząd z domkami)."));
            }
            int s = 37;
            String[][] pal = {GREEN, GOLD, PINK};
            for (CalendarType t : CalendarType.values()) {
                String[] g = pal[t.ordinal()];
                inv.setItem(s++, model(t.model(), Msg.g(t.display, g[0], g[1]),
                        sep(),
                        kv("Drzwiczek", String.valueOf(plugin.calendars().days(t))),
                        kv("Skala domyślna", f(plugin.calendars().defaultScale(t))),
                        sep(),
                        hint("LPM: postaw przed sobą"),
                        hint("PPM: daj przedmiot do stawiania")));
            }
            inv.setItem(41, btn(Material.CHEST, "Edytor nagród", GREEN,
                    "<gray>Nagrody dla każdego dnia", "<gray>i każdego typu kalendarza.", "", hint("Kliknij, aby otworzyć")));
            inv.setItem(42, btn(Material.COMPARATOR, "Ustawienia globalne", PURPLE,
                    "<gray>Jasność, dźwięki, efekty,", "<gray>napisy, śnieg i inne.", "", hint("Kliknij, aby otworzyć")));
            inv.setItem(43, btn(Material.REPEATER, "Przeładuj plugin", RED,
                    "<gray>config.yml, rewards.yml, data.yml", "", hint("Kliknij, aby przeładować")));
            inv.setItem(40, btn(Material.WRITABLE_BOOK, "Ostatnia aktywność", AQUA,
                    "<gray>Kto i kiedy otwierał drzwiczki.", "", hint("Kliknij, aby zobaczyć")));
            inv.setItem(45, page > 0 ? btn(Material.ARROW, "« Poprzednia", AQUA, "<gray>Strona " + page + "/" + pages) : pane(Material.BLACK_STAINED_GLASS_PANE));
            inv.setItem(49, btn(Material.PAPER, "Strona " + (page + 1) + " / " + pages, WARM));
            inv.setItem(53, page < pages - 1 ? btn(Material.ARROW, "Następna »", AQUA, "<gray>Strona " + (page + 2) + "/" + pages) : pane(Material.BLACK_STAINED_GLASS_PANE));
        }

        private ItemStack icon(AdventCalendar c) {
            return model(c.type.model(), Msg.g(c.title(), WARM[0], WARM[1]),
                    sep(),
                    kv("ID", c.id),
                    kv("Typ", c.type.display),
                    kv("Świat", c.world + " <dark_gray>(" + (int) c.x + ", " + (int) c.y + ", " + (int) c.z + ")"),
                    kv("Skala", f(c.scale)),
                    kv("Tryb", c.mode.display),
                    kv("Stan", c.spawned() ? "<green>✔ aktywny" : "<red>✖ nieaktywny"),
                    kv("Graczy / otwarć", c.opened.size() + " / " + c.openedCount()),
                    sep(),
                    hint("LPM: zarządzaj"),
                    hint("PPM: teleportuj się"));
        }

        @Override
        void click(InventoryClickEvent e) {
            if (!top(e)) return;
            Player p = (Player) e.getWhoClicked();
            int s = e.getSlot();
            if (slotId.containsKey(s)) {
                AdventCalendar c = plugin.calendars().get(slotId.get(s));
                if (c == null) return;
                if (e.isRightClick()) {
                    Location l = plugin.calendars().frontLocation(c);
                    if (l != null) { p.closeInventory(); p.teleport(l); }
                } else new CalMenu(plugin, c).open(p);
                return;
            }
            switch (s) {
                case 45 -> { page--; render(); }
                case 53 -> { page++; render(); }
                case 37, 38, 39 -> {
                    CalendarType t = CalendarType.values()[s - 37];
                    if (e.isRightClick()) {
                        p.getInventory().addItem(plugin.calendars().placeItem(t));
                        Msg.send(p, "Dodano przedmiot: <gold>" + t.display);
                    } else {
                        AdventCalendar c = plugin.calendars().placeInFront(p, t, null);
                        Msg.send(p, "Postawiono <gold>" + t.display + "</gold> (id: <white>" + c.id + "</white>).");
                        render();
                    }
                }
                case 41 -> new RewardTypes(plugin).open(p);
                case 42 -> new Settings(plugin).open(p);
                case 40 -> new Activity(plugin).open(p);
                case 43 -> { plugin.reloadAll(); Msg.send(p, "<green>Przeładowano."); render(); }
                default -> {}
            }
        }
    }

    // ============================================================ MENU KALENDARZA
    public static final class CalMenu extends Menu {
        private final AdventCalendar c;

        public CalMenu(AdwentPlugin plugin, AdventCalendar c) {
            super(plugin);
            this.c = c;
            inv = Bukkit.createInventory(this, 54, Msg.c(title("Kalendarz: ", WARM) + "<white>" + Msg.esc(c.id)));
            render();
        }

        void render() {
            frame(inv);
            int days = plugin.calendars().days(c.type);
            inv.setItem(4, model(c.type.model(), Msg.g(c.title(), WARM[0], WARM[1]),
                    sep(), kv("ID", c.id), kv("Typ", c.type.display), kv("Świat", c.world),
                    kv("Skala", f(c.scale)), kv("Obrót", (int) c.yaw + "°"),
                    kv("Drzwiczek", String.valueOf(days))));

            // --- rozmiar i położenie
            inv.setItem(10, btn(Material.RED_CONCRETE, "Zmniejsz", RED,
                    "<gray>LPM <white>-0.25  <gray>PPM <white>-0.05", "<gray>SHIFT <white>-1.0"));
            inv.setItem(11, btn(Material.SPYGLASS, "Skala: " + f(c.scale), AQUA,
                    "<gray>Kliknij, aby wpisać", "<gray>dokładną wartość na czacie.", "", hint("Wpisz skalę")));
            inv.setItem(12, btn(Material.LIME_CONCRETE, "Powiększ", GREEN,
                    "<gray>LPM <white>+0.25  <gray>PPM <white>+0.05", "<gray>SHIFT <white>+1.0"));
            inv.setItem(13, btn(Material.AMETHYST_SHARD, "Skala domyślna", PURPLE,
                    "<gray>Przywraca " + f(plugin.calendars().defaultScale(c.type)) + " dla tego typu."));
            inv.setItem(14, btn(Material.ARROW, "Obróć ⟲ −90°", GOLD, kv("Obecnie", (int) c.yaw + "°")));
            inv.setItem(15, btn(Material.ARROW, "Obróć ⟳ +90°", GOLD, kv("Obecnie", (int) c.yaw + "°")));
            inv.setItem(16, btn(Material.ENDER_PEARL, "Przenieś tutaj", PURPLE, "<gray>Na Twoją aktualną pozycję."));

            // --- zachowanie
            inv.setItem(19, btn(Material.CRAFTING_TABLE, "Typ: " + c.type.display, GOLD,
                    "<gray>Kliknij, aby zmienić na następny.", "<dark_gray>Mały → Duży → Ogromny"));
            inv.setItem(20, btn(Material.CLOCK, "Tryb: " + c.mode.display, AQUA, "<gray>Kliknij, aby przełączyć:", "<dark_gray>wg daty / dowolnie"));
            inv.setItem(21, btn(Material.RED_DYE, "Symulowany dzień −", RED, "<gray>SHIFT: <white>−5"));
            inv.setItem(22, btn(Material.PAPER, "Dzień: " + (c.simulatedDay == 0 ? "prawdziwa data" : String.valueOf(c.simulatedDay)), AQUA,
                    "<gray>Do testów - udaje, że jest ten", "<gray>dzień grudnia. <white>0<gray> = wyłączone."));
            inv.setItem(23, btn(Material.LIME_DYE, "Symulowany dzień +", GREEN, "<gray>SHIFT: <white>+5"));
            inv.setItem(24, btn(Material.ENDER_EYE, "Przetasuj drzwiczki", PINK, "<gray>Nowa losowa kolejność numerów."));
            inv.setItem(25, btn(c.shuffle ? Material.LIME_DYE : Material.GRAY_DYE, "Kolejność: " + (c.shuffle ? "losowa" : "po kolei"), GOLD,
                    "<gray>Kliknij, aby przełączyć."));

            // --- narzędzia
            inv.setItem(28, btn(Material.COMPASS, "Teleportuj się", AQUA, "<gray>Przed kalendarz."));
            inv.setItem(29, btn(Material.NAME_TAG, "Zmień napis", GOLD,
                    kv("Teraz", c.title()), "<gray>MiniMessage, <white>off<gray> = domyślny."));
            inv.setItem(30, btn(Material.BOOK, "Statystyki", AQUA,
                    sep(), kv("Graczy otwierało", String.valueOf(c.opened.size())),
                    kv("Otwartych drzwiczek", String.valueOf(c.openedCount())),
                    kv("Maks. możliwych", String.valueOf(c.opened.size() * days)),
                    "<gray>" + bar(c.openedCount(), Math.max(1, c.opened.size() * days))));
            inv.setItem(31, btn(Material.CHEST_MINECART, "Daj przedmiot do stawiania", GREEN, "<gray>Typ: " + c.type.display));
            inv.setItem(32, btn(Material.STRUCTURE_BLOCK, "Duplikuj", PURPLE, "<gray>Kopia w Twojej pozycji."));
            inv.setItem(33, btn(Material.PLAYER_HEAD, "Gracze i postęp", AQUA,
                    "<gray>Zobacz i edytuj postęp", "<gray>każdego gracza.", "", hint("Kliknij, aby otworzyć")));

            // --- strefa niebezpieczna
            inv.setItem(37, btn(Material.TNT, "Resetuj postęp wszystkich", RED, "<gray>Zamyka wszystkie drzwiczki.", "", hint("SHIFT + klik, aby potwierdzić")));
            inv.setItem(43, btn(Material.BARRIER, "Usuń kalendarz", RED, "<gray>Bezpowrotnie.", "", hint("SHIFT + klik, aby potwierdzić")));
            inv.setItem(45, btn(Material.ARROW, "« Wróć", AQUA));
            inv.setItem(49, btn(Material.OAK_DOOR, "Zamknij", RED));
        }

        @Override
        void click(InventoryClickEvent e) {
            if (!top(e)) return;
            Player p = (Player) e.getWhoClicked();
            CalendarManager m = plugin.calendars();
            double step = e.isShiftClick() ? 1.0 : (e.isRightClick() ? 0.05 : 0.25);
            int dstep = e.isShiftClick() ? 5 : 1;
            switch (e.getSlot()) {
                case 10 -> m.setScale(c, c.scale - step);
                case 12 -> m.setScale(c, c.scale + step);
                case 13 -> m.setScale(c, m.defaultScale(c.type));
                case 11 -> {
                    plugin.prompt(p, "Wpisz nową skalę (np. <white>2.5</white>):", s -> {
                        if (s.equalsIgnoreCase("anuluj")) { new CalMenu(plugin, c).open(p); return; }
                        try {
                            m.setScale(c, Double.parseDouble(s.replace(',', '.')));
                            Msg.send(p, "<green>Ustawiono skalę " + f(c.scale));
                        } catch (NumberFormatException ex) {
                            Msg.send(p, "<red>To nie jest liczba.");
                        }
                        new CalMenu(plugin, c).open(p);
                    });
                    return;
                }
                case 14 -> m.setYaw(c, c.yaw - 90f);
                case 15 -> m.setYaw(c, c.yaw + 90f);
                case 16 -> m.moveTo(c, p.getLocation());
                case 19 -> m.setType(c, c.type.next());
                case 20 -> { c.mode = c.mode.next(); m.rebuild(c); }
                case 21 -> { c.simulatedDay = Math.max(0, c.simulatedDay - dstep); m.saveSoon(); }
                case 23 -> { c.simulatedDay = Math.min(31, c.simulatedDay + dstep); m.saveSoon(); }
                case 24 -> m.reshuffle(c);
                case 25 -> { c.shuffle = !c.shuffle; m.rebuild(c); }
                case 28 -> {
                    Location l = m.frontLocation(c);
                    if (l != null) { p.closeInventory(); p.teleport(l); }
                    return;
                }
                case 29 -> {
                    plugin.prompt(p, "Wpisz nowy napis (lub <white>off</white>):", s -> {
                        if (!s.equalsIgnoreCase("anuluj")) {
                            c.label = s.equalsIgnoreCase("off") ? null : s;
                            m.rebuild(c);
                        }
                        new CalMenu(plugin, c).open(p);
                    });
                    return;
                }
                case 31 -> {
                    p.getInventory().addItem(m.placeItem(c.type));
                    return;
                }
                case 33 -> { new PlayersMenu(plugin, c, 0).open(p); return; }
                case 32 -> {
                    AdventCalendar copy = m.duplicate(c, p.getLocation());
                    Msg.send(p, "<green>Utworzono kopię: <white>" + copy.id);
                    return;
                }
                case 37 -> {
                    if (!e.isShiftClick()) { Msg.send(p, "<yellow>Kliknij z SHIFT, aby potwierdzić reset."); return; }
                    m.resetProgress(c, null);
                    Msg.send(p, "<green>Zresetowano postęp wszystkich graczy.");
                }
                case 43 -> {
                    if (!e.isShiftClick()) { Msg.send(p, "<yellow>Kliknij z SHIFT, aby potwierdzić usunięcie."); return; }
                    m.delete(c);
                    Msg.send(p, "<green>Usunięto kalendarz <white>" + c.id);
                    new Main(plugin, 0).open(p);
                    return;
                }
                case 45 -> { new Main(plugin, 0).open(p); return; }
                case 49 -> { p.closeInventory(); return; }
                default -> { return; }
            }
            render();
        }
    }

    // ============================================================ EDYTOR NAGRÓD: wybór typu
    public static final class RewardTypes extends Menu {
        public RewardTypes(AdwentPlugin plugin) {
            super(plugin);
            inv = Bukkit.createInventory(this, 27, Msg.c(title("Edytor nagród", GREEN)));
            frame(inv);
            String[][] pal = {GREEN, GOLD, PINK};
            int s = 11;
            for (CalendarType t : CalendarType.values()) {
                String[] g = pal[t.ordinal()];
                inv.setItem(s, model(t.model(), Msg.g(t.display, g[0], g[1]), sep(),
                        kv("Drzwiczek", String.valueOf(plugin.calendars().days(t))), sep(), hint("Kliknij, aby edytować nagrody")));
                s += 2;
            }
            inv.setItem(22, btn(Material.ARROW, "« Wróć", AQUA));
        }

        @Override
        void click(InventoryClickEvent e) {
            if (!top(e)) return;
            Player p = (Player) e.getWhoClicked();
            switch (e.getSlot()) {
                case 11 -> new RewardDays(plugin, CalendarType.SMALL).open(p);
                case 13 -> new RewardDays(plugin, CalendarType.LARGE).open(p);
                case 15 -> new RewardDays(plugin, CalendarType.HUGE).open(p);
                case 22 -> new Main(plugin, 0).open(p);
                default -> {}
            }
        }
    }

    // ============================================================ EDYTOR NAGRÓD: wybór dnia
    public static final class RewardDays extends Menu {
        private static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43};
        private final CalendarType type;

        public RewardDays(AdwentPlugin plugin, CalendarType type) {
            super(plugin);
            this.type = type;
            inv = Bukkit.createInventory(this, 54, Msg.c(title("Nagrody: ", GREEN) + "<white>" + type.display));
            frame(inv);
            int n = plugin.calendars().days(type);
            for (int d = 1; d <= n && d <= SLOTS.length; d++) {
                RewardManager.Reward r = plugin.rewards().get(type, d);
                ItemStack icon = r.items.isEmpty() ? new ItemStack(Material.CHEST) : r.items.get(0).clone();
                ItemMeta im = icon.getItemMeta();
                im.displayName(Msg.c(Msg.g("Dzień " + d, GOLD[0], GOLD[1])));
                im.lore(List.of(
                        Msg.c(sep()),
                        Msg.c(kv("Przedmiotów", String.valueOf(r.items.size()))),
                        Msg.c(kv("Komend", String.valueOf(r.commands.size()))),
                        Msg.c(kv("Typ", r.custom ? "<green>własna" : "<dark_gray>domyślna")),
                        Msg.c(sep()),
                        Msg.c(hint("Kliknij, aby edytować"))));
                icon.setItemMeta(im);
                inv.setItem(SLOTS[d - 1], icon);
            }
            inv.setItem(45, btn(Material.ARROW, "« Wróć", AQUA));
        }

        @Override
        void click(InventoryClickEvent e) {
            if (!top(e)) return;
            Player p = (Player) e.getWhoClicked();
            int s = e.getSlot();
            if (s == 45) { new RewardTypes(plugin).open(p); return; }
            int n = plugin.calendars().days(type);
            for (int i = 0; i < SLOTS.length && i < n; i++) {
                if (SLOTS[i] == s) { new RewardEdit(plugin, type, i + 1).open(p); return; }
            }
        }
    }

    // ============================================================ EDYTOR NAGRÓD: konkretny dzień
    public static final class RewardEdit extends Menu {
        private final CalendarType type;
        private final int day;
        private boolean skip;
        private final List<String> commands = new ArrayList<>();
        private String message;

        public RewardEdit(AdwentPlugin plugin, CalendarType type, int day) {
            super(plugin);
            this.type = type;
            this.day = day;
            inv = Bukkit.createInventory(this, 54, Msg.c(title("Dzień " + day, GOLD) + " <dark_gray>/ <white>" + type.display));
            RewardManager.Reward r = plugin.rewards().get(type, day);
            int i = 0;
            for (ItemStack it : r.items) if (i < 45) inv.setItem(i++, it.clone());
            commands.addAll(r.commands);
            message = r.message;
            controls();
        }

        private void controls() {
            for (int i = 45; i < 54; i++) inv.setItem(i, pane(i % 2 == 0 ? Material.LIME_STAINED_GLASS_PANE : Material.WHITE_STAINED_GLASS_PANE));
            inv.setItem(45, btn(Material.ARROW, "« Wróć (zapisuje)", AQUA));
            List<String> lore = new ArrayList<>();
            lore.add(sep());
            if (commands.isEmpty()) lore.add("<dark_gray>(brak komend)");
            for (String c : commands) lore.add("<dark_gray>▪ <white>/" + Msg.esc(c));
            lore.add(sep());
            lore.add("<gray>Zmienne: <white>{player} {uuid} {day} {calendar}");
            inv.setItem(46, btn(Material.BOOK, "Komendy (" + commands.size() + ")", AQUA, lore.toArray(new String[0])));
            inv.setItem(47, btn(Material.COMMAND_BLOCK, "Dodaj komendę", GREEN, "<gray>Wpiszesz ją na czacie (bez /).", "<gray>Wykona ją konsola."));
            inv.setItem(48, btn(Material.BARRIER, "Usuń ostatnią komendę", RED));
            inv.setItem(49, btn(Material.OAK_SIGN, "Wiadomość dla gracza", GOLD,
                    kv("Teraz", message == null ? "<dark_gray>(brak)" : Msg.esc(message)),
                    "<gray>MiniMessage + {player}. <white>off<gray> = usuń."));
            inv.setItem(50, btn(Material.TNT, "Przywróć domyślną", RED, "", hint("SHIFT + klik, aby potwierdzić")));
            inv.setItem(51, btn(Material.HOPPER, "Kopiuj na następny dzień", GOLD, "<gray>Zapisuje i kopiuje tę nagrodę", "<gray>na dzień " + (day + 1) + "."));
            inv.setItem(52, btn(Material.ENDER_CHEST, "Kopiuj na wszystkie dni", PURPLE, "<gray>Nadpisuje nagrody wszystkich dni.", "", hint("SHIFT + klik, aby potwierdzić")));
            inv.setItem(53, btn(Material.PAPER, "Wrzuć przedmioty wyżej", PURPLE, "<gray>Zapisuje się przy zamknięciu."));
        }

        private List<ItemStack> items() {
            List<ItemStack> l = new ArrayList<>();
            for (int i = 0; i < 45; i++) {
                ItemStack it = inv.getItem(i);
                if (it != null && it.getType() != Material.AIR) l.add(it.clone());
            }
            return l;
        }

        private void copyTo(int d) {
            plugin.rewards().set(type, d, items(), new ArrayList<>(commands), message);
        }

        private void save() {
            List<ItemStack> items = new ArrayList<>();
            for (int i = 0; i < 45; i++) {
                ItemStack it = inv.getItem(i);
                if (it != null && it.getType() != Material.AIR) items.add(it.clone());
            }
            plugin.rewards().set(type, day, items, commands, message);
        }

        @Override
        void click(InventoryClickEvent e) {
            int raw = e.getRawSlot();
            if (raw >= 45 && raw < 54) {
                e.setCancelled(true);
                Player p = (Player) e.getWhoClicked();
                switch (raw) {
                    case 45 -> new RewardDays(plugin, type).open(p); // zamknięcie zapisuje
                    case 47 -> plugin.prompt(p, "Wpisz komendę do wykonania z konsoli (bez /):", s -> {
                        if (!s.equalsIgnoreCase("anuluj")) commands.add(s.startsWith("/") ? s.substring(1) : s);
                        save();
                        new RewardEdit(plugin, type, day).open(p);
                    });
                    case 48 -> {
                        if (!commands.isEmpty()) commands.remove(commands.size() - 1);
                        controls();
                    }
                    case 49 -> plugin.prompt(p, "Wpisz wiadomość dla gracza (lub <white>off</white>):", s -> {
                        if (!s.equalsIgnoreCase("anuluj")) message = s.equalsIgnoreCase("off") ? null : s;
                        save();
                        new RewardEdit(plugin, type, day).open(p);
                    });
                    case 51 -> {
                        if (day >= plugin.calendars().days(type)) { Msg.send(p, "<yellow>To ostatni dzień."); return; }
                        copyTo(day + 1);
                        Msg.send(p, "<green>Skopiowano nagrodę na dzień <white>" + (day + 1));
                    }
                    case 52 -> {
                        if (!e.isShiftClick()) { Msg.send(p, "<yellow>Kliknij z SHIFT, aby skopiować na wszystkie dni."); return; }
                        for (int d = 1; d <= plugin.calendars().days(type); d++) if (d != day) copyTo(d);
                        Msg.send(p, "<green>Skopiowano nagrodę na wszystkie dni.");
                    }
                    case 50 -> {
                        if (!e.isShiftClick()) { Msg.send(p, "<yellow>Kliknij z SHIFT, aby potwierdzić."); return; }
                        skip = true;
                        plugin.rewards().reset(type, day);
                        new RewardEdit(plugin, type, day).open(p);
                    }
                    default -> {}
                }
                return;
            }
            if (e.getAction() == InventoryAction.COLLECT_TO_CURSOR) e.setCancelled(true);
        }

        @Override
        void drag(InventoryDragEvent e) {
            for (int s : e.getRawSlots()) if (s >= 45 && s < 54) { e.setCancelled(true); return; }
        }

        @Override
        void close(InventoryCloseEvent e) {
            if (!skip) save();
        }
    }

    // ============================================================ USTAWIENIA GLOBALNE
    public static final class Settings extends Menu {
        private static final String[][] FLAGS = {
                {"fullbright", "Pełna jasność", "Kalendarze świecą także w ciemności."},
                {"sounds", "Dźwięki", "Dźwięki otwierania drzwiczek."},
                {"particles", "Efekty cząsteczkowe", "Fajerwerki przy otwarciu."},
                {"titles", "Tytuł na ekranie", "Duży napis po otwarciu drzwiczek."},
                {"announce", "Ogłoszenia na czacie", "Informuj wszystkich o otwarciu."},
                {"ambient", "Śnieg i płomienie", "Padający śnieg i iskry świec."},
                {"label", "Napis nad kalendarzem", "Nazwa unosząca się nad kalendarzem."},
                {"catch-up", "Nadrabianie zaległości", "Można otwierać dni z przeszłości."},
                {"claim-gui", "Okno odbioru nagrody", "Klik w drzwiczki pokazuje podgląd nagrody."},
                {"join-reminder", "Przypomnienie po wejściu", "Informuj o dostępnych drzwiczkach."},
                {"new-day-alert", "Alert o nowym dniu", "Powiadom graczy online o nowych drzwiczkach."},
                {"custom-gui", "Okna z teksturami", "Piękne tła okien (wymaga paczki tekstur)."}
        };
        private static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 16, 20, 21, 22, 23, 24};

        public Settings(AdwentPlugin plugin) {
            super(plugin);
            inv = Bukkit.createInventory(this, 54, Msg.c(title("Ustawienia globalne", PURPLE)));
            render();
        }

        void render() {
            frame(inv);
            for (int i = 0; i < FLAGS.length; i++) {
                boolean on = plugin.calendars().flag(FLAGS[i][0]);
                inv.setItem(SLOTS[i], btn(on ? Material.LIME_DYE : Material.GRAY_DYE, FLAGS[i][1], on ? GREEN : RED,
                        "<gray>" + FLAGS[i][2], sep(),
                        kv("Stan", on ? "<green>✔ WŁĄCZONE" : "<red>✖ WYŁĄCZONE"), "", hint("Kliknij, aby przełączyć")));
            }
            inv.setItem(49, btn(Material.ARROW, "« Wróć", AQUA));
        }

        @Override
        void click(InventoryClickEvent e) {
            if (!top(e)) return;
            Player p = (Player) e.getWhoClicked();
            int s = e.getSlot();
            if (s == 49) { new Main(plugin, 0).open(p); return; }
            for (int i = 0; i < SLOTS.length; i++) {
                if (SLOTS[i] != s) continue;
                String key = FLAGS[i][0];
                plugin.calendars().setFlag(key, !plugin.calendars().flag(key));
                if (key.equals("fullbright") || key.equals("label")) plugin.calendars().respawnAll();
                render();
                return;
            }
        }
    }

    // ============================================================ LISTA GRACZY KALENDARZA
    public static final class PlayersMenu extends Menu {
        private final AdventCalendar c;
        private int page;
        private final Map<Integer, UUID> slotUuid = new HashMap<>();

        public PlayersMenu(AdwentPlugin plugin, AdventCalendar c, int page) {
            super(plugin);
            this.c = c;
            this.page = page;
            inv = Bukkit.createInventory(this, 54, Msg.c(title("Gracze: ", AQUA) + "<white>" + Msg.esc(c.id)));
            render();
        }

        private ItemStack head(UUID u) {
            int n = plugin.calendars().days(c.type);
            int done = c.opened.getOrDefault(u, Set.of()).size();
            ItemStack it = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta sm = (SkullMeta) it.getItemMeta();
            sm.setOwningPlayer(Bukkit.getOfflinePlayer(u));
            sm.displayName(Msg.c(Msg.g(Msg.esc(pname(u)), WARM[0], WARM[1])));
            sm.lore(Arrays.asList(
                    Msg.c(sep()),
                    Msg.c(kv("Otwarte", done + " / " + n)),
                    Msg.c("<gray>" + bar(done, n)),
                    Msg.c(kv("Status", Bukkit.getPlayer(u) != null ? "<green>online" : "<gray>offline")),
                    Msg.c(sep()),
                    Msg.c(hint("Kliknij, aby edytować postęp"))));
            it.setItemMeta(sm);
            return it;
        }

        void render() {
            frame(inv);
            for (int s : GRID) inv.setItem(s, null);
            slotUuid.clear();
            Set<UUID> all = new LinkedHashSet<>(c.opened.keySet());
            for (Player o : Bukkit.getOnlinePlayers()) all.add(o.getUniqueId());
            List<UUID> list = new ArrayList<>(all);
            list.sort(Comparator.comparing(u -> pname(u).toLowerCase(Locale.ROOT)));
            int per = GRID.length;
            int pages = Math.max(1, (int) Math.ceil(list.size() / (double) per));
            page = Math.max(0, Math.min(page, pages - 1));
            for (int i = 0; i < per; i++) {
                int idx = page * per + i;
                if (idx >= list.size()) break;
                UUID u = list.get(idx);
                inv.setItem(GRID[i], head(u));
                slotUuid.put(GRID[i], u);
            }
            inv.setItem(4, btn(Material.BOOK, "Gracze (" + list.size() + ")", AQUA, "<gray>Online oraz ci, którzy otwierali."));
            inv.setItem(45, page > 0 ? btn(Material.ARROW, "« Poprzednia", AQUA) : pane(Material.BLACK_STAINED_GLASS_PANE));
            inv.setItem(48, btn(Material.ARROW, "« Wróć do kalendarza", AQUA));
            inv.setItem(53, page < pages - 1 ? btn(Material.ARROW, "Następna »", AQUA) : pane(Material.BLACK_STAINED_GLASS_PANE));
        }

        @Override
        void click(InventoryClickEvent e) {
            if (!top(e)) return;
            Player p = (Player) e.getWhoClicked();
            int s = e.getSlot();
            if (slotUuid.containsKey(s)) { new PlayerProgress(plugin, c, slotUuid.get(s)).open(p); return; }
            switch (s) {
                case 45 -> { page--; render(); }
                case 53 -> { page++; render(); }
                case 48 -> new CalMenu(plugin, c).open(p);
                default -> {}
            }
        }
    }

    // ============================================================ POSTĘP JEDNEGO GRACZA
    public static final class PlayerProgress extends Menu {
        private final AdventCalendar c;
        private final UUID target;

        public PlayerProgress(AdwentPlugin plugin, AdventCalendar c, UUID target) {
            super(plugin);
            this.c = c;
            this.target = target;
            inv = Bukkit.createInventory(this, 54, Msg.c(title("Postęp: ", AQUA) + "<white>" + Msg.esc(pname(target))));
            render();
        }

        void render() {
            frame(inv);
            CalendarManager m = plugin.calendars();
            int n = m.days(c.type);
            Set<Integer> done = c.opened.getOrDefault(target, Set.of());
            for (int d = 1; d <= n && d <= GRID28.length; d++) {
                boolean o = done.contains(d);
                ItemStack it = btn(o ? Material.LIME_CONCRETE : Material.RED_CONCRETE, "Dzień " + d + (o ? " ✔" : ""), o ? GREEN : RED,
                        o ? "<green>Otwarte" : "<red>Zamknięte", "",
                        hint(o ? "Klik: zamknij (bez cofania nagrody)" : "Klik: oznacz jako otwarte"),
                        o ? "<dark_gray>" : hint("SHIFT: przyznaj nagrodę (gracz online)"));
                it.setAmount(Math.min(64, d));
                inv.setItem(GRID28[d - 1], it);
            }
            int pend = m.pendingCount(target);
            inv.setItem(4, btn(Material.PLAYER_HEAD, pname(target), WARM, kv("Otwarte", done.size() + " / " + n), "<gray>" + bar(done.size(), n)));
            inv.setItem(45, btn(Material.ARROW, "« Wróć", AQUA));
            inv.setItem(47, btn(Material.LIME_DYE, "Otwórz wszystkie", GREEN, "<gray>Bez przyznawania nagród.", "", hint("SHIFT + klik, aby potwierdzić")));
            inv.setItem(48, btn(Material.TNT, "Zamknij wszystkie", RED, "<gray>Resetuje postęp tego gracza.", "", hint("SHIFT + klik, aby potwierdzić")));
            inv.setItem(50, btn(Material.CHEST, "Nieodebrane nagrody", GOLD, kv("Przedmiotów", String.valueOf(pend)), "", hint("SHIFT + klik: wyczyść")));
        }

        @Override
        void click(InventoryClickEvent e) {
            if (!top(e)) return;
            Player p = (Player) e.getWhoClicked();
            CalendarManager m = plugin.calendars();
            int s = e.getSlot();
            int n = m.days(c.type);
            for (int d = 1; d <= n && d <= GRID28.length; d++) {
                if (GRID28[d - 1] != s) continue;
                boolean o = c.opened.getOrDefault(target, Set.of()).contains(d);
                Player t = Bukkit.getPlayer(target);
                if (!o && e.isShiftClick()) {
                    if (t == null) { Msg.send(p, "<red>Gracz jest offline."); return; }
                    m.open(t, c, d, true);
                } else {
                    m.setOpened(target, c, d, !o);
                }
                render();
                return;
            }
            switch (s) {
                case 45 -> new PlayersMenu(plugin, c, 0).open(p);
                case 47 -> {
                    if (!e.isShiftClick()) { Msg.send(p, "<yellow>Kliknij z SHIFT, aby potwierdzić."); return; }
                    for (int d = 1; d <= n; d++) m.setOpened(target, c, d, true);
                    render();
                }
                case 48 -> {
                    if (!e.isShiftClick()) { Msg.send(p, "<yellow>Kliknij z SHIFT, aby potwierdzić."); return; }
                    m.resetProgress(c, target);
                    render();
                }
                case 50 -> {
                    if (!e.isShiftClick()) { Msg.send(p, "<yellow>Kliknij z SHIFT, aby wyczyścić."); return; }
                    m.clearPending(target);
                    render();
                }
                default -> {}
            }
        }
    }

    // ============================================================ OSTATNIA AKTYWNOŚĆ
    public static final class Activity extends Menu {
        public Activity(AdwentPlugin plugin) {
            super(plugin);
            inv = Bukkit.createInventory(this, 54, Msg.c(title("Ostatnia aktywność", AQUA)));
            frame(inv);
            List<String> list = plugin.calendars().activity();
            if (list.isEmpty()) {
                inv.setItem(22, btn(Material.BARRIER, "Brak aktywności", RED, "<gray>Nikt jeszcze nie otwierał drzwiczek", "<gray>od ostatniego startu serwera."));
            }
            for (int i = 0; i < list.size() && i < GRID28.length; i++) {
                inv.setItem(GRID28[i], item(Material.PAPER, list.get(i)));
            }
            inv.setItem(45, btn(Material.ARROW, "« Wróć", AQUA));
        }

        @Override
        void click(InventoryClickEvent e) {
            if (!top(e)) return;
            if (e.getSlot() == 45) new Main(plugin, 0).open((Player) e.getWhoClicked());
        }
    }
}
