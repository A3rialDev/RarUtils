package net.rarsmp.rarutils.language;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

public final class LanguageGuiListener implements Listener {

    private final RarUtils plugin;

    public LanguageGuiListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!(event.getInventory().getHolder() instanceof LanguageGuiHolder holder)) {
            return;
        }
        event.setCancelled(true);
        LanguageRenderContext.track(player);

        int slot = event.getRawSlot();
        if (slot < 0 || slot >= event.getView().getTopInventory().getSize()) {
            return;
        }

        FileConfiguration config = plugin.getLanguageConfig();
        int closeSlot = config.getInt("gui.controls.close-slot", 49);
        LanguageGuiService guiService = plugin.getLanguageGuiService();
        LanguageService languageService = plugin.getLanguageService();
        if (guiService == null || languageService == null) {
            return;
        }

        if (slot == closeSlot) {
            guiService.playUiClickSound(player);
            player.closeInventory();
            return;
        }

        String languageId = holder.languageIdForSlot(slot);
        if (languageId == null) {
            return;
        }

        String current = languageService.getLanguage(player);
        if (languageId.equalsIgnoreCase(current)) {
            guiService.playAlreadySelectedSound(player);
            return;
        }

        languageService.setLanguage(player, languageId, () -> {
            guiService.playSelectSound(player);
            guiService.open(player);
        });
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof LanguageGuiHolder) {
            event.setCancelled(true);
        }
    }
}
