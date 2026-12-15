package pl.adwent;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class RewardManager {
    public static final class Reward {
        public final List<ItemStack> items = new ArrayList<>();
        public final List<String> commands = new ArrayList<>();
        public String message;
        public boolean custom;
    }

    private static final Material[] POOL = {Material.BREAD, Material.COOKED_BEEF, Material.IRON_INGOT, Material.GOLD_INGOT,
            Material.EMERALD, Material.EXPERIENCE_BOTTLE, Material.DIAMOND, Material.GOLDEN_CARROT};
    private static final int[] BASE = {8, 6, 8, 6, 4, 8, 2, 8};

    private final AdwentPlugin plugin;
    private final File file;
    private YamlConfiguration yml;

    public RewardManager(AdwentPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "rewards.yml");
        load();
    }

    public void load() {
        yml = YamlConfiguration.loadConfiguration(file);
    }

    private void write() {
        try {
            plugin.getDataFolder().mkdirs();
            yml.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Nie można zapisać rewards.yml: " + e.getMessage());
        }
    }

    public Reward get(CalendarType t, int day) {
        String p = t.name() + "." + day;
        Reward r = new Reward();
        if (yml.isConfigurationSection(p)) {
            r.custom = true;
            for (Object o : yml.getList(p + ".items", new ArrayList<>())) if (o instanceof ItemStack is) r.items.add(is);
            r.commands.addAll(yml.getStringList(p + ".commands"));
            r.message = yml.getString(p + ".message");
            return r;
        }
        int mult = switch (t) {
            case SMALL -> 1;
            case LARGE -> 2;
            case HUGE -> 4;
        };
        int last = plugin.calendars().days(t);
        if (day == last) {
            r.items.add(new ItemStack(Material.DIAMOND_BLOCK, Math.min(64, mult)));
            r.items.add(new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, Math.min(64, mult)));
            r.message = "<gold>Wesołych Świąt, {player}! <red>❤";
        } else {
            int i = (day - 1) % POOL.length;
            r.items.add(new ItemStack(POOL[i], Math.min(64, BASE[i] * mult)));
        }
        return r;
    }

    public void set(CalendarType t, int day, List<ItemStack> items, List<String> commands, String message) {
        String p = t.name() + "." + day;
        yml.set(p, null);
        yml.set(p + ".items", items);
        yml.set(p + ".commands", commands);
        if (message != null && !message.isBlank()) yml.set(p + ".message", message);
        write();
    }

    public void reset(CalendarType t, int day) {
        yml.set(t.name() + "." + day, null);
        write();
    }
}
