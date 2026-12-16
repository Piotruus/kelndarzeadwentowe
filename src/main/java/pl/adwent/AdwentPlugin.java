package pl.adwent;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class AdwentPlugin extends JavaPlugin {
    public NamespacedKey keyCalendar, keyDay, keyPlace;
    private CalendarManager calendars;
    private RewardManager rewards;
    private PackServer pack;
    private final Map<UUID, Consumer<String>> prompts = new ConcurrentHashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        saveResource("AdwentPack.zip", true);
        keyCalendar = new NamespacedKey(this, "calendar");
        keyDay = new NamespacedKey(this, "day");
        keyPlace = new NamespacedKey(this, "place");

        rewards = new RewardManager(this);
        calendars = new CalendarManager(this);
        calendars.load();
        pack = new PackServer(this);
        pack.start();

        Bukkit.getPluginManager().registerEvents(new MainListener(this), this);
        Bukkit.getPluginManager().registerEvents(new MenuListener(this), this);
        AdwentCommand cmd = new AdwentCommand(this);
        getCommand("adwent").setExecutor(cmd);
        getCommand("adwent").setTabCompleter(cmd);
        getCommand("kalendarz").setExecutor(cmd);
        getCommand("kalendarz").setTabCompleter(cmd);

        Bukkit.getScheduler().runTask(this, () -> calendars.spawnAll());
        Bukkit.getScheduler().runTaskTimer(this, () -> calendars.ambient(), 40L, 40L);
        Bukkit.getScheduler().runTaskTimer(this, () -> calendars.save(), 6000L, 6000L);
        Bukkit.getScheduler().runTaskTimer(this, () -> calendars.verify(), 200L, 100L);
        Bukkit.getScheduler().runTaskTimer(this, () -> calendars.flames(), 40L, 6L);
        Bukkit.getScheduler().runTaskTimer(this, () -> calendars.tickNewDay(), 1200L, 1200L);
        getLogger().info("AdwentCalendars włączony. Kalendarzy: " + calendars.all().size());
    }

    @Override
    public void onDisable() {
        if (calendars != null) {
            calendars.save();
            calendars.despawnAll();
        }
        if (pack != null) pack.stop();
    }

    public void reloadAll() {
        calendars.save();
        calendars.despawnAll();
        reloadConfig();
        rewards.load();
        calendars.load();
        calendars.spawnAll();
    }

    public CalendarManager calendars() { return calendars; }
    public RewardManager rewards() { return rewards; }
    public PackServer pack() { return pack; }

    /** Prosi gracza o wpisanie tekstu na czacie. */
    public void prompt(Player p, String text, Consumer<String> done) {
        prompts.put(p.getUniqueId(), done);
        Bukkit.getScheduler().runTask(this, () -> p.closeInventory());
        Msg.send(p, text + " <dark_gray>(wpisz <white>anuluj</white>, aby przerwać)");
    }

    public Consumer<String> takePrompt(UUID u) { return prompts.remove(u); }
}
