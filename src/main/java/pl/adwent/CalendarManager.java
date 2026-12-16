package pl.adwent;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;

public final class CalendarManager {
    // Układ siatki drzwiczek w jednostkach modelu (16 = 1 blok) - zgodny z modelami house_*.json
    private static final double AREA_X1 = 23.0, AREA_Y1 = 21.0, AREA_W = 30.0, AREA_H = 19.5, DOOR_Z = 3.75;

    private final AdwentPlugin plugin;
    private final Map<String, AdventCalendar> calendars = new LinkedHashMap<>();
    private final Map<String, Boolean> flags = new HashMap<>();
    private final File file;
    private final AtomicBoolean savePending = new AtomicBoolean(false);
    private final Map<UUID, Long> lastUse = new HashMap<>();
    private final Map<UUID, List<ItemStack>> pending = new HashMap<>();
    private final LinkedList<String> activity = new LinkedList<>();
    private final Set<UUID> packLoaded = new HashSet<>();
    private int lastAlertDay = -1;

    public enum DayState { CLAIMED, AVAILABLE, FUTURE, MISSED, CLOSED }

    public CalendarManager(AdwentPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "data.yml");
    }

    // ------------------------------------------------------------------ konfiguracja
    public int days(CalendarType t) {
        return Math.min(24, Math.max(1, plugin.getConfig().getInt("types." + t.name() + ".days", t.defDays)));
    }

    public int cols(CalendarType t) {
        return Math.max(1, plugin.getConfig().getInt("types." + t.name() + ".columns", t.defCols));
    }

    public double defaultScale(CalendarType t) {
        return plugin.getConfig().getDouble("types." + t.name() + ".scale", t.defScale);
    }

    public double maxScale() {
        return plugin.getConfig().getDouble("max-scale", 20.0);
    }

    public boolean flag(String key) {
        Boolean b = flags.get(key);
        return b != null ? b : plugin.getConfig().getBoolean("settings." + key, true);
    }

    public void setFlag(String key, boolean v) {
        flags.put(key, v);
        saveSoon();
    }

    private float rotOffset() {
        return (float) plugin.getConfig().getDouble("rotation-offset", 0);
    }

    // ------------------------------------------------------------------ dostęp
    public Collection<AdventCalendar> all() { return calendars.values(); }
    public AdventCalendar get(String id) { return id == null ? null : calendars.get(id.toLowerCase(Locale.ROOT)); }
    public List<String> ids() { return new ArrayList<>(calendars.keySet()); }

    // ------------------------------------------------------------------ zapis / odczyt
    public void load() {
        calendars.clear();
        flags.clear();
        pending.clear();
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection st = y.getConfigurationSection("settings");
        if (st != null) for (String k : st.getKeys(false)) flags.put(k, st.getBoolean(k));
        ConfigurationSection pd = y.getConfigurationSection("pending");
        if (pd != null) {
            for (String k : pd.getKeys(false)) {
                try {
                    List<ItemStack> l = new ArrayList<>();
                    for (Object o : pd.getList(k, new ArrayList<>())) if (o instanceof ItemStack is) l.add(is);
                    if (!l.isEmpty()) pending.put(UUID.fromString(k), l);
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        ConfigurationSection cs = y.getConfigurationSection("calendars");
        if (cs == null) return;
        for (String id : cs.getKeys(false)) {
            ConfigurationSection s = cs.getConfigurationSection(id);
            if (s == null) continue;
            CalendarType t = CalendarType.parse(s.getString("type", "LARGE"));
            if (t == null) t = CalendarType.LARGE;
            AdventCalendar c = new AdventCalendar(id, t);
            c.world = s.getString("world", "world");
            c.x = s.getDouble("x");
            c.y = s.getDouble("y");
            c.z = s.getDouble("z");
            c.yaw = (float) s.getDouble("yaw");
            c.scale = s.getDouble("scale", defaultScale(t));
            try {
                c.mode = AdventCalendar.UnlockMode.valueOf(s.getString("mode", "DATE"));
            } catch (IllegalArgumentException ex) {
                c.mode = AdventCalendar.UnlockMode.DATE;
            }
            c.simulatedDay = s.getInt("simulated-day", 0);
            c.seed = s.getLong("seed", new Random().nextLong());
            c.shuffle = s.getBoolean("shuffle", true);
            c.label = s.getString("label");
            ConfigurationSection op = s.getConfigurationSection("opened");
            if (op != null) {
                for (String u : op.getKeys(false)) {
                    try {
                        c.opened.put(UUID.fromString(u), new HashSet<>(op.getIntegerList(u)));
                    } catch (IllegalArgumentException ignored) {
                    }
                }
            }
            calendars.put(id, c);
        }
    }

    public synchronized void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Map.Entry<String, Boolean> e : flags.entrySet()) y.set("settings." + e.getKey(), e.getValue());
        for (Map.Entry<UUID, List<ItemStack>> e : pending.entrySet()) {
            if (!e.getValue().isEmpty()) y.set("pending." + e.getKey(), e.getValue());
        }
        for (AdventCalendar c : calendars.values()) {
            String p = "calendars." + c.id + ".";
            y.set(p + "type", c.type.name());
            y.set(p + "world", c.world);
            y.set(p + "x", c.x);
            y.set(p + "y", c.y);
            y.set(p + "z", c.z);
            y.set(p + "yaw", (double) c.yaw);
            y.set(p + "scale", c.scale);
            y.set(p + "mode", c.mode.name());
            y.set(p + "simulated-day", c.simulatedDay);
            y.set(p + "seed", c.seed);
            y.set(p + "shuffle", c.shuffle);
            y.set(p + "label", c.label);
            for (Map.Entry<UUID, Set<Integer>> e : c.opened.entrySet()) {
                if (e.getValue().isEmpty()) continue;
                List<Integer> l = new ArrayList<>(e.getValue());
                Collections.sort(l);
                y.set(p + "opened." + e.getKey(), l);
            }
        }
        try {
            plugin.getDataFolder().mkdirs();
            y.save(file);
        } catch (IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "Nie udało się zapisać data.yml", ex);
        }
    }

    public void saveSoon() {
        if (savePending.compareAndSet(false, true)) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                savePending.set(false);
                save();
            }, 40L);
        }
    }

    // ------------------------------------------------------------------ tworzenie / edycja
    private static String sanitize(String s) {
        String r = s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "-");
        return r.isBlank() ? "kalendarz" : r;
    }

    public static float normYaw(float y) {
        float r = y % 360f;
        return r < 0 ? r + 360f : r;
    }

    public static float snapYaw(float y) {
        return normYaw(Math.round(y / 90f) * 90f);
    }

    public AdventCalendar create(CalendarType t, String name, Location loc, float yaw) {
        String base = sanitize(name == null ? t.key : name);
        String id = base;
        int i = 2;
        while (calendars.containsKey(id)) id = base + "-" + (i++);
        AdventCalendar c = new AdventCalendar(id, t);
        c.world = loc.getWorld().getName();
        c.x = loc.getX();
        c.y = loc.getY();
        c.z = loc.getZ();
        c.yaw = snapYaw(yaw);
        c.scale = defaultScale(t);
        c.seed = new Random().nextLong();
        calendars.put(id, c);
        spawn(c);
        syncAll();
        saveSoon();
        return c;
    }

    /** Miejsce przed graczem (kalendarz stawiany przodem do niego). */
    public AdventCalendar placeInFront(Player p, CalendarType t, String name) {
        float yaw = snapYaw(p.getLocation().getYaw() + 180f);
        Vector dir = p.getLocation().getDirection().setY(0);
        if (dir.lengthSquared() < 1e-6) dir = new Vector(0, 0, 1);
        dir.normalize().multiply(1.0 + 0.6 * defaultScale(t));
        Location l = p.getLocation().clone().add(dir);
        l.setY(Math.floor(p.getLocation().getY() + 0.01));
        return create(t, name, l, yaw);
    }

    public void delete(AdventCalendar c) {
        despawn(c);
        calendars.remove(c.id);
        saveSoon();
    }

    public void rebuild(AdventCalendar c) {
        spawn(c);
        syncAll();
        saveSoon();
    }

    public void setScale(AdventCalendar c, double s) {
        c.scale = Math.round(Math.max(0.25, Math.min(maxScale(), s)) * 100.0) / 100.0;
        rebuild(c);
    }

    public void setYaw(AdventCalendar c, float yaw) {
        c.yaw = snapYaw(yaw);
        rebuild(c);
    }

    public void moveTo(AdventCalendar c, Location l) {
        c.world = l.getWorld().getName();
        c.x = l.getX();
        c.y = l.getY();
        c.z = l.getZ();
        rebuild(c);
    }

    public void setType(AdventCalendar c, CalendarType t) {
        c.type = t;
        rebuild(c);
    }

    public void reshuffle(AdventCalendar c) {
        c.seed = new Random().nextLong();
        rebuild(c);
    }

    public void resetProgress(AdventCalendar c, UUID only) {
        if (only == null) c.opened.clear();
        else c.opened.remove(only);
        syncAll();
        saveSoon();
    }

    public Location frontLocation(AdventCalendar c) {
        World w = Bukkit.getWorld(c.world);
        if (w == null) return null;
        float yaw = normYaw(c.yaw + rotOffset());
        double fx = -Math.sin(Math.toRadians(yaw)), fz = Math.cos(Math.toRadians(yaw));
        double d = 1.5 + 1.1 * c.scale;
        return new Location(w, c.x + fx * d, c.y, c.z + fz * d, normYaw(yaw + 180f), 0f);
    }

    // ------------------------------------------------------------------ układ drzwiczek
    public List<Integer> slotDays(AdventCalendar c) {
        int n = days(c.type);
        List<Integer> l = new ArrayList<>();
        for (int i = 1; i <= n; i++) l.add(i);
        if (c.shuffle) Collections.shuffle(l, new Random(c.seed));
        return l;
    }

    // ------------------------------------------------------------------ spawn encji
    public void spawnAll() {
        for (AdventCalendar c : calendars.values()) spawn(c);
        syncAll();
    }

    public void spawnWorld(World w) {
        for (AdventCalendar c : calendars.values()) if (c.world.equals(w.getName()) && !c.spawned()) spawn(c);
        syncAll();
    }

    public void despawnAll() {
        for (AdventCalendar c : calendars.values()) despawn(c);
    }

    public void respawnAll() {
        for (AdventCalendar c : calendars.values()) spawn(c);
        syncAll();
    }

    public void despawn(AdventCalendar c) {
        for (Entity e : c.entities) if (e != null) e.remove();
        if (c.house != null) c.house.remove();
        c.entities.clear();
        c.closed.clear();
        c.open.clear();
        c.house = null;
        World w = Bukkit.getWorld(c.world);
        if (w != null) for (int[] t : c.tickets) w.removePluginChunkTicket(t[0], t[1], plugin);
        c.tickets.clear();
    }

    private ItemStack modelItem(String model) {
        ItemStack it = new ItemStack(Material.PAPER);
        ItemMeta m = it.getItemMeta();
        NamespacedKey k = NamespacedKey.fromString(model);
        if (k != null) m.setItemModel(k);
        it.setItemMeta(m);
        return it;
    }

    private ItemDisplay spawnDisplay(World w, Location loc, String model, Vector3f scale, boolean visible, String id) {
        boolean fb = flag("fullbright");
        return w.spawn(loc, ItemDisplay.class, d -> {
            d.setItemStack(modelItem(model));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), scale, new AxisAngle4f()));
            if (fb) d.setBrightness(new Display.Brightness(15, 15));
            d.setViewRange(2.0f);
            d.setPersistent(false);
            d.setVisibleByDefault(visible);
            d.getPersistentDataContainer().set(plugin.keyCalendar, PersistentDataType.STRING, id);
        });
    }

    public void spawn(AdventCalendar c) {
        despawn(c);
        World w = Bukkit.getWorld(c.world);
        if (w == null) return;
        double S = c.scale;
        float yaw = normYaw(c.yaw + rotOffset());

        // chunk tickets, żeby cały kalendarz był zawsze załadowany
        double r = 2.2 * S + 1;
        int cx1 = (int) Math.floor(c.x - r) >> 4, cx2 = (int) Math.floor(c.x + r) >> 4;
        int cz1 = (int) Math.floor(c.z - r) >> 4, cz2 = (int) Math.floor(c.z + r) >> 4;
        for (int cx = cx1; cx <= cx2; cx++) {
            for (int cz = cz1; cz <= cz2; cz++) {
                w.getChunkAt(cx, cz);
                w.addPluginChunkTicket(cx, cz, plugin);
                c.tickets.add(new int[]{cx, cz});
            }
        }

        Location origin = new Location(w, c.x, c.y + 0.5 * S, c.z, yaw, 0f);
        c.house = spawnDisplay(w, origin, c.type.model(), new Vector3f((float) S), true, c.id);

        // drzwiczki
        List<Integer> slots = slotDays(c);
        int cols = Math.min(cols(c.type), slots.size());
        int rows = (int) Math.ceil(slots.size() / (double) cols);
        double cellW = AREA_W / cols, cellH = AREA_H / rows;
        double fx = -Math.sin(Math.toRadians(yaw)), fz = Math.cos(Math.toRadians(yaw));
        double rx = fz, rz = -fx; // prawa ręka patrzącego na front
        float sx = (float) (cellW * 0.88 / 16.0 * S), sy = (float) (cellH * 0.88 / 16.0 * S);
        float sz = Math.min(sx, sy);
        float hitW = sx, hitH = sy;

        for (int i = 0; i < slots.size(); i++) {
            int day = slots.get(i);
            int col = i % cols, row = i / cols;
            double mx = AREA_X1 - (col + 0.5) * cellW;
            double my = AREA_Y1 - (row + 0.5) * cellH;
            double right = (8 - mx) / 16.0 * S, up = (my - 8) / 16.0 * S, fwd = (8 - DOOR_Z) / 16.0 * S;
            Location dl = origin.clone().add(rx * right + fx * fwd, up, rz * right + fz * fwd);
            Vector3f sc = new Vector3f(sx, sy, sz);
            ItemDisplay cl = spawnDisplay(w, dl, "adwent:door_closed_" + day, sc, true, c.id);
            ItemDisplay op = spawnDisplay(w, dl, "adwent:door_open_" + day, sc, false, c.id);
            c.closed.put(day, cl);
            c.open.put(day, op);
            c.entities.add(cl);
            c.entities.add(op);

            Location il = dl.clone().add(0, -hitH / 2.0, 0);
            il.setYaw(0f);
            Interaction in = w.spawn(il, Interaction.class, e -> {
                e.setInteractionWidth(hitW);
                e.setInteractionHeight(hitH);
                e.setResponsive(true);
                e.setPersistent(false);
                e.getPersistentDataContainer().set(plugin.keyCalendar, PersistentDataType.STRING, c.id);
                e.getPersistentDataContainer().set(plugin.keyDay, PersistentDataType.INTEGER, day);
            });
            c.entities.add(in);
        }

        // napis nad kalendarzem
        if (flag("label")) {
            Location tl = new Location(w, c.x, c.y + 2.0 * S + 0.35 + 0.1 * S, c.z);
            float ls = (float) Math.max(1.0, S * 0.7);
            TextDisplay td = w.spawn(tl, TextDisplay.class, t -> {
                t.text(Msg.c("<gradient:#ff4d4d:#ffd166><bold>" + c.title() + "</bold></gradient>"));
                t.setBillboard(Display.Billboard.CENTER);
                t.setShadowed(true);
                t.setDefaultBackground(false);
                t.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
                t.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(ls), new AxisAngle4f()));
                t.setPersistent(false);
            });
            c.entities.add(td);
        }
    }

    // ------------------------------------------------------------------ widoczność per gracz
    public void sync(Player p) {
        for (AdventCalendar c : calendars.values()) {
            if (!c.spawned()) continue;
            Set<Integer> done = c.opened.getOrDefault(p.getUniqueId(), Collections.emptySet());
            for (Map.Entry<Integer, ItemDisplay> e : c.closed.entrySet()) {
                ItemDisplay cl = e.getValue(), op = c.open.get(e.getKey());
                if (cl == null || op == null) continue;
                if (done.contains(e.getKey())) {
                    p.hideEntity(plugin, cl);
                    p.showEntity(plugin, op);
                } else {
                    p.showEntity(plugin, cl);
                    p.hideEntity(plugin, op);
                }
            }
        }
    }

    public void syncAll() {
        for (Player p : Bukkit.getOnlinePlayers()) sync(p);
    }

    // ------------------------------------------------------------------ otwieranie
    public int availableDay(AdventCalendar c) {
        if (c.mode == AdventCalendar.UnlockMode.FREE) return 99;
        if (c.simulatedDay > 0) return c.simulatedDay;
        ZoneId zone;
        try {
            zone = ZoneId.of(plugin.getConfig().getString("timezone", "Europe/Warsaw"));
        } catch (Exception ex) {
            zone = ZoneId.systemDefault();
        }
        LocalDate now = LocalDate.now(zone);
        if (now.getMonthValue() == 12) return now.getDayOfMonth();
        return plugin.getConfig().getBoolean("date-lock.open-outside-december", false) ? 99 : 0;
    }

    public void open(Player p, AdventCalendar c, int day, boolean force) {
        int n = days(c.type);
        if (day < 1 || day > n) return;
        long now = System.currentTimeMillis();
        Long last = lastUse.get(p.getUniqueId());
        if (!force && last != null && now - last < 350) return;
        lastUse.put(p.getUniqueId(), now);
        Set<Integer> done = c.opened.computeIfAbsent(p.getUniqueId(), k -> new HashSet<>());
        if (done.contains(day)) {
            Msg.bar(p, "<yellow>✔ Te drzwiczki (<white>" + day + "</white>) już otworzyłeś!");
            if (flag("sounds")) p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1.2f);
            return;
        }
        if (!force) {
            int avail = availableDay(c);
            boolean catchUp = flag("catch-up") || avail >= 99;
            boolean ok = catchUp ? day <= avail : day == avail;
            if (!ok) {
                if (avail == 0) Msg.bar(p, "<red>🔒 Kalendarz otworzy się dopiero <white>1 grudnia</white>!");
                else if (day > avail) Msg.bar(p, "<red>🔒 Te drzwiczki otworzą się <white>" + day + " grudnia</white>!");
                else Msg.bar(p, "<red>✖ Tych drzwiczek nie można już otworzyć.");
                if (flag("sounds")) p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 0.9f);
                return;
            }
        }
        done.add(day);
        logActivity(p.getName(), day, c.id);

        RewardManager.Reward r = plugin.rewards().get(c.type, day);
        boolean stored = false;
        for (ItemStack it : r.items) {
            Map<Integer, ItemStack> left = p.getInventory().addItem(it.clone());
            if (!left.isEmpty()) {
                addPending(p.getUniqueId(), left.values());
                stored = true;
            }
        }
        if (stored) Msg.send(p, "<yellow>Ekwipunek pełny! Reszta nagrody czeka na Ciebie: <white>/kalendarz odbierz");
        for (String cmd : r.commands) {
            String run = cmd.startsWith("/") ? cmd.substring(1) : cmd;
            run = run.replace("{player}", p.getName()).replace("{uuid}", p.getUniqueId().toString())
                    .replace("{day}", String.valueOf(day)).replace("{calendar}", c.id);
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), run);
        }
        notifyOpened(p, c, day, r);

        ItemDisplay cl = c.closed.get(day), op = c.open.get(day);
        if (cl != null && op != null) {
            p.hideEntity(plugin, cl);
            p.showEntity(plugin, op);
            Location dl = cl.getLocation();
            if (flag("particles")) {
                p.spawnParticle(Particle.FIREWORK, dl, 30, 0.25 * c.scale, 0.25 * c.scale, 0.25 * c.scale, 0.04);
                p.spawnParticle(Particle.SNOWFLAKE, dl, 20, 0.3 * c.scale, 0.3 * c.scale, 0.3 * c.scale, 0.02);
            }
        }
        if (flag("sounds")) {
            p.playSound(p.getLocation(), Sound.BLOCK_CHEST_OPEN, 0.8f, 1.1f);
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.4f);
        }
        if (flag("announce")) {
            Bukkit.broadcast(Msg.c(Msg.PREFIX + "<gray><white>" + Msg.esc(p.getName()) + "</white> otworzył drzwiczki <gold>" + day + "</gold> w kalendarzu adwentowym!"));
        }
        saveSoon();
    }

    // ------------------------------------------------------------------ efekty tła
    public void ambient() {
        if (!flag("ambient")) return;
        for (AdventCalendar c : calendars.values()) {
            if (!c.spawned()) continue;
            World w = c.house.getWorld();
            Location l = c.house.getLocation();
            if (w.getNearbyPlayers(l, 28).isEmpty()) continue;
            double S = c.scale;
            w.spawnParticle(Particle.SNOWFLAKE, c.x, c.y + 2.1 * S, c.z, 8, 1.1 * S, 0.2 * S, 1.1 * S, 0.01);
        }
    }


    // ------------------------------------------------------------------ powiadomienia
    private void notifyOpened(Player p, AdventCalendar c, int day, RewardManager.Reward r) {
        List<Component> lines = new ArrayList<>();
        lines.add(Msg.c("  " + Msg.g("❄ " + c.type.display + " ❄", "#ff4d4d", "#ffd166")));
        lines.add(Msg.c("  <gray>Otworzyłeś drzwiczki <gold><bold>#" + day + "</bold></gold><gray>!"));
        if (!r.items.isEmpty() || !r.commands.isEmpty()) {
            lines.add(Msg.c(""));
            lines.add(Msg.c("  " + Msg.gl("🎁 Twoja nagroda:", "#ffd166", "#ff9f43")));
            for (Component l : PlayerGui.rewardLines(r)) lines.add(Component.text("   ").append(l));
        }
        if (r.message != null && !r.message.isBlank()) {
            lines.add(Msg.c(""));
            lines.add(Component.text("  ").append(Msg.c(r.message.replace("{player}", Msg.esc(p.getName())))));
        }
        lines.add(Msg.c(""));
        lines.add(Msg.c("  " + Msg.OPEN_BTN));
        p.sendMessage(Msg.c(Msg.BAR));
        for (Component l : lines) p.sendMessage(l);
        p.sendMessage(Msg.c(Msg.BAR));
        Msg.bar(p, Msg.g("🎁 Dzień #" + day + " odebrany!", "#43e97b", "#38f9d7"));
        if (flag("titles")) {
            Component sub = Msg.c("<gray>Drzwiczki otwarte!");
            if (!r.items.isEmpty()) {
                ItemStack it = r.items.get(0);
                ItemMeta im = it.getItemMeta();
                Component nm = (im != null && im.hasDisplayName() && im.displayName() != null)
                        ? im.displayName() : Component.translatable(it.getType().translationKey());
                sub = Component.text(it.getAmount() + "x ", NamedTextColor.GOLD).append(nm.colorIfAbsent(NamedTextColor.WHITE));
                if (r.items.size() > 1) sub = sub.append(Component.text("  +" + (r.items.size() - 1), NamedTextColor.GRAY));
            }
            p.showTitle(Title.title(Msg.c(Msg.g("Dzień #" + day, "#ff4d4d", "#ffd166")), sub,
                    Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(1800), Duration.ofMillis(500))));
        }
    }

    private void alertBox(Player p, String headline, int avail, int pend) {
        List<String> lines = new ArrayList<>();
        lines.add("  " + Msg.g("❄ KALENDARZ ADWENTOWY ❄", "#ff4d4d", "#ffd166"));
        lines.add("  <gray>" + headline);
        if (avail > 0) lines.add("  <gray>Do otwarcia: <gold><bold>" + avail + "</bold></gold> <gray>drzwiczek");
        if (pend > 0) lines.add("  <gray>Nieodebrane nagrody: <gold>" + pend + "</gold> <dark_gray>(/kalendarz odbierz)");
        lines.add("");
        lines.add("  " + Msg.OPEN_BTN);
        Msg.box(p, lines.toArray(new String[0]));
        if (flag("sounds")) p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.9f, 1.4f);
    }

    private int availableCount(Player p) {
        int avail = 0;
        for (AdventCalendar c : calendars.values()) {
            if (!c.spawned() || c.mode != AdventCalendar.UnlockMode.DATE) continue;
            for (int d = 1; d <= days(c.type); d++) if (state(p.getUniqueId(), c, d) == DayState.AVAILABLE) avail++;
        }
        return avail;
    }

    /** Co minutę sprawdza, czy zaczął się nowy dzień grudnia, i powiadamia graczy. */
    public void tickNewDay() {
        if (!flag("new-day-alert")) return;
        ZoneId zone;
        try {
            zone = ZoneId.of(plugin.getConfig().getString("timezone", "Europe/Warsaw"));
        } catch (Exception ex) {
            zone = ZoneId.systemDefault();
        }
        LocalDate now = LocalDate.now(zone);
        if (now.getMonthValue() != 12) { lastAlertDay = -1; return; }
        int dom = now.getDayOfMonth();
        if (lastAlertDay == -1) { lastAlertDay = dom; return; }
        if (dom == lastAlertDay) return;
        lastAlertDay = dom;
        for (Player p : Bukkit.getOnlinePlayers()) {
            int avail = availableCount(p);
            if (avail > 0) alertBox(p, "Nowy dzień grudnia - <gold>drzwiczki #" + dom + "</gold> są już dostępne!", avail, pendingCount(p.getUniqueId()));
        }
    }

    // ------------------------------------------------------------------ paczka tekstur / własne okna
    public void packStatus(Player p, PlayerResourcePackStatusEvent.Status st) {
        if (st == PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED) packLoaded.add(p.getUniqueId());
        else if (st == PlayerResourcePackStatusEvent.Status.DECLINED || st == PlayerResourcePackStatusEvent.Status.FAILED_DOWNLOAD) packLoaded.remove(p.getUniqueId());
    }

    public void packForget(UUID u) {
        packLoaded.remove(u);
    }

    /** Czy pokazać okna z własnymi teksturami (gracz ma paczkę albo serwer jej nie wysyła). */
    public boolean useCustomGui(Player p) {
        if (!flag("custom-gui")) return false;
        if (plugin.pack().url().isEmpty()) return true;
        return packLoaded.contains(p.getUniqueId());
    }

    // ------------------------------------------------------------------ stany dni, skrzynia nagród, dziennik
    public DayState state(UUID u, AdventCalendar c, int day) {
        Set<Integer> done = c.opened.get(u);
        if (done != null && done.contains(day)) return DayState.CLAIMED;
        int avail = availableDay(c);
        if (avail == 0) return DayState.CLOSED;
        boolean catchUp = flag("catch-up") || avail >= 99;
        if (day > avail) return DayState.FUTURE;
        if (!catchUp && day != avail) return DayState.MISSED;
        return DayState.AVAILABLE;
    }

    public void setOpened(UUID u, AdventCalendar c, int day, boolean open) {
        Set<Integer> s = c.opened.computeIfAbsent(u, k -> new HashSet<>());
        if (open) s.add(day);
        else s.remove(day);
        Player p = Bukkit.getPlayer(u);
        if (p != null) sync(p);
        saveSoon();
    }

    public void addPending(UUID u, Collection<ItemStack> items) {
        List<ItemStack> l = pending.computeIfAbsent(u, k -> new ArrayList<>());
        for (ItemStack it : items) l.add(it.clone());
        saveSoon();
    }

    public int pendingCount(UUID u) {
        List<ItemStack> l = pending.get(u);
        if (l == null) return 0;
        int n = 0;
        for (ItemStack it : l) n += it.getAmount();
        return n;
    }

    public void clearPending(UUID u) {
        pending.remove(u);
        saveSoon();
    }

    /** Przenosi nieodebrane nagrody do ekwipunku (ile się zmieści). */
    public void claimPending(Player p) {
        List<ItemStack> list = pending.get(p.getUniqueId());
        if (list == null || list.isEmpty()) {
            Msg.send(p, "<gray>Nie masz nieodebranych nagród.");
            return;
        }
        List<ItemStack> keep = new ArrayList<>();
        for (ItemStack is : list) keep.addAll(p.getInventory().addItem(is).values());
        if (keep.isEmpty()) {
            pending.remove(p.getUniqueId());
            Msg.send(p, "<green>Odebrano wszystkie nagrody!");
            if (flag("sounds")) p.playSound(p.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.8f, 1.2f);
        } else {
            pending.put(p.getUniqueId(), keep);
            Msg.send(p, "<yellow>Część nagród nadal czeka - zrób miejsce w ekwipunku i użyj <white>/kalendarz odbierz");
        }
        saveSoon();
    }

    private void logActivity(String player, int day, String id) {
        String time = java.time.LocalTime.now().withNano(0).toString();
        activity.addFirst("<dark_gray>[" + time + "] <white>" + Msg.esc(player) + " <gray>otworzył dzień <gold>" + day + " <dark_gray>(" + id + ")");
        while (activity.size() > 100) activity.removeLast();
    }

    public List<String> activity() {
        return new ArrayList<>(activity);
    }

    /** Przypomnienie po wejściu na serwer. */
    public void remind(Player p) {
        if (!flag("join-reminder")) return;
        int pend = pendingCount(p.getUniqueId());
        int avail = availableCount(p);
        if (avail > 0 || pend > 0) alertBox(p, "Witaj ponownie, <white>" + Msg.esc(p.getName()) + "</white>!", avail, pend);
    }

    /** Otwiera menu gracza: najbliższy kalendarz albo wybór. */
    public void openFor(Player p) {
        List<AdventCalendar> list = new ArrayList<>();
        for (AdventCalendar c : calendars.values()) if (c.spawned()) list.add(c);
        if (list.isEmpty()) {
            Msg.send(p, "<red>Nie ma jeszcze żadnych kalendarzy.");
            return;
        }
        AdventCalendar best = null;
        double bd = 16.0 * 16.0;
        for (AdventCalendar c : list) {
            if (!c.world.equals(p.getWorld().getName())) continue;
            double d = p.getLocation().distanceSquared(new Location(p.getWorld(), c.x, c.y, c.z));
            if (d < bd) { bd = d; best = c; }
        }
        if (best == null && list.size() == 1) best = list.get(0);
        if (best != null) new PlayerGui.Cal(plugin, best, p).open(p);
        else new PlayerGui.Pick(plugin, p).open(p);
    }

    // ------------------------------------------------------------------ naprawa i efekty
    /** Odtwarza kalendarze, których encje zniknęły (np. po /kill @e). */
    public void verify() {
        for (AdventCalendar c : calendars.values()) {
            if (Bukkit.getWorld(c.world) == null) continue;
            boolean bad = !c.spawned();
            if (!bad) {
                for (Entity e : c.entities) {
                    if (e != null && !e.isValid()) { bad = true; break; }
                }
            }
            if (bad) {
                spawn(c);
                syncAll();
            }
        }
    }

    public Location modelPoint(AdventCalendar c, double mx, double my, double mz) {
        World w = Bukkit.getWorld(c.world);
        if (w == null) return null;
        double S = c.scale;
        float yaw = normYaw(c.yaw + rotOffset());
        double fx = -Math.sin(Math.toRadians(yaw)), fz = Math.cos(Math.toRadians(yaw));
        double rx = fz, rz = -fx;
        double right = (8 - mx) / 16.0 * S, up = my / 16.0 * S, fwd = (8 - mz) / 16.0 * S;
        return new Location(w, c.x + rx * right + fx * fwd, c.y + up, c.z + rz * right + fz * fwd);
    }

    private static final double[][] FLAMES = {{-12.75, 13.7, 7.75}, {28.25, 11.5, 7.75}};
    private static final double[] FLAME_CREAM = {-11.4, 10.3, 11.9};

    /** Iskry nad płomieniami świec (Duży i Ogromny). */
    public void flames() {
        if (!flag("ambient")) return;
        for (AdventCalendar c : calendars.values()) {
            if (!c.spawned() || c.type == CalendarType.SMALL) continue;
            Location base = c.house.getLocation();
            if (base.getWorld().getNearbyPlayers(base, 24).isEmpty()) continue;
            for (double[] f : FLAMES) puff(c, f);
            if (c.type == CalendarType.HUGE) puff(c, FLAME_CREAM);
        }
    }

    private void puff(AdventCalendar c, double[] f) {
        Location l = modelPoint(c, f[0], f[1], f[2]);
        if (l == null) return;
        double s = 0.02 * c.scale;
        l.getWorld().spawnParticle(Particle.SMALL_FLAME, l, 1, s, s, s, 0.0);
    }

    public AdventCalendar duplicate(AdventCalendar src, Location loc) {
        AdventCalendar c = create(src.type, src.id + "-kopia", loc, src.yaw);
        c.scale = src.scale;
        c.mode = src.mode;
        c.label = src.label;
        c.shuffle = src.shuffle;
        c.simulatedDay = src.simulatedDay;
        rebuild(c);
        return c;
    }

    // ------------------------------------------------------------------ przedmiot do stawiania
    public ItemStack placeItem(CalendarType t) {
        ItemStack it = modelItem(t.model());
        ItemMeta m = it.getItemMeta();
        m.displayName(Msg.c("<gradient:#ff4d4d:#ffd166><bold>" + t.display + "</bold></gradient>"));
        m.lore(List.of(
                Msg.c("<gray>Kliknij PPM na blok, aby postawić."),
                Msg.c("<dark_gray>Kalendarz obróci się przodem do Ciebie.")));
        m.getPersistentDataContainer().set(plugin.keyPlace, PersistentDataType.STRING, t.name());
        it.setItemMeta(m);
        return it;
    }
}
