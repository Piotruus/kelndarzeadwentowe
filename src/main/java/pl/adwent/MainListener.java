package pl.adwent;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.*;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.function.Consumer;

public final class MainListener implements Listener {
    private final AdwentPlugin plugin;

    public MainListener(AdwentPlugin plugin) {
        this.plugin = plugin;
    }

    // ---------------------------------------------------------------- synchronizacja widoczności
    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!p.isOnline()) return;
            if (plugin.getConfig().getBoolean("resource-pack.send-on-join", true)) plugin.pack().send(p);
            plugin.calendars().sync(p);
            plugin.calendars().remind(p);
        }, 20L);
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> plugin.calendars().sync(p), 10L);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> plugin.calendars().sync(p), 10L);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent e) {
        Bukkit.getScheduler().runTask(plugin, () -> plugin.calendars().spawnWorld(e.getWorld()));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        plugin.takePrompt(e.getPlayer().getUniqueId());
        plugin.calendars().packForget(e.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onPack(PlayerResourcePackStatusEvent e) {
        plugin.calendars().packStatus(e.getPlayer(), e.getStatus());
    }

    // ---------------------------------------------------------------- klik w drzwiczki
    @EventHandler(priority = EventPriority.HIGH)
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        Entity en = e.getRightClicked();
        if (!(en instanceof Interaction)) return;
        String id = en.getPersistentDataContainer().get(plugin.keyCalendar, PersistentDataType.STRING);
        Integer day = en.getPersistentDataContainer().get(plugin.keyDay, PersistentDataType.INTEGER);
        if (id == null || day == null) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        AdventCalendar c = plugin.calendars().get(id);
        if (c == null) return;
        if (p.isSneaking() && p.hasPermission("adwent.admin")) {
            new Gui.CalMenu(plugin, c).open(p);
            return;
        }
        if (!p.hasPermission("adwent.use")) {
            Msg.send(p, "<red>Nie masz uprawnień.");
            return;
        }
        if (plugin.calendars().flag("claim-gui")) new PlayerGui.Claim(plugin, c, day, p).open(p);
        else plugin.calendars().open(p, c, day, false);
    }

    // ---------------------------------------------------------------- stawianie przedmiotem
    @EventHandler(priority = EventPriority.HIGH)
    public void onPlace(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack it = e.getItem();
        if (it == null || !it.hasItemMeta()) return;
        String t = it.getItemMeta().getPersistentDataContainer().get(plugin.keyPlace, PersistentDataType.STRING);
        if (t == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (!p.hasPermission("adwent.admin")) {
            Msg.send(p, "<red>Nie masz uprawnień do stawiania kalendarzy.");
            return;
        }
        Block b = e.getClickedBlock();
        if (b == null) return;
        CalendarType type = CalendarType.parse(t);
        if (type == null) return;
        Location loc = b.getRelative(e.getBlockFace()).getLocation().add(0.5, 0, 0.5);
        float yaw = CalendarManager.snapYaw(p.getLocation().getYaw() + 180f);
        AdventCalendar c = plugin.calendars().create(type, null, loc, yaw);
        if (p.getGameMode() != GameMode.CREATIVE) it.setAmount(it.getAmount() - 1);
        Msg.send(p, "Postawiono <gold>" + type.display + "</gold> (id: <white>" + c.id + "</white>). Zarządzaj: <white>SHIFT + PPM</white> na drzwiczki lub <white>/adwent</white>.");
    }

    // ---------------------------------------------------------------- odpowiedzi z czatu
    @EventHandler
    public void onChat(AsyncChatEvent e) {
        Consumer<String> c = plugin.takePrompt(e.getPlayer().getUniqueId());
        if (c == null) return;
        e.setCancelled(true);
        String text = PlainTextComponentSerializer.plainText().serialize(e.message());
        Bukkit.getScheduler().runTask(plugin, () -> c.accept(text));
    }
}
