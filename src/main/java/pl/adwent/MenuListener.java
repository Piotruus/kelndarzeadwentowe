package pl.adwent;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.InventoryHolder;

public final class MenuListener implements Listener {
    private final AdwentPlugin plugin;

    public MenuListener(AdwentPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        InventoryHolder h = e.getView().getTopInventory().getHolder();
        if (h instanceof Gui.Menu m) {
            if (m.adminOnly() && !e.getWhoClicked().hasPermission("adwent.admin")) {
                e.setCancelled(true);
                return;
            }
            m.click(e);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        InventoryHolder h = e.getView().getTopInventory().getHolder();
        if (h instanceof Gui.Menu m) m.drag(e);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        InventoryHolder h = e.getView().getTopInventory().getHolder();
        if (h instanceof Gui.Menu m) m.close(e);
    }
}
