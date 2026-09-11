package net.rarsmp.rarutils.guard;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;

public final class GuardRegionSettingsListener implements Listener {

    private final RarUtils plugin;

    public GuardRegionSettingsListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof GuardRegionSettingsHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        event.setCancelled(true);

        GuardService guard = plugin.getGuardService();
        GuardRegionSettingsGuiService gui = plugin.getGuardRegionSettingsGuiService();
        if (guard == null || gui == null) {
            return;
        }

        FileConfiguration config = plugin.getGuardConfig();
        int slot = event.getSlot();
        String action = gui.actionForSlot(holder.guiType(), slot);
        if (action == null || !GuiUtil.hasTopInventoryItem(event)) {
            return;
        }

        SoundUtil.play(player, config, "ui-click");

        if ("close".equals(action)) {
            player.closeInventory();
            return;
        }

        if ("back".equals(action)) {
            gui.openMain(player, holder.regionId());
            return;
        }

        if ("open-custom".equals(action)) {
            gui.openCustom(player, holder.regionId());
            return;
        }

        if ("spawn-center".equals(action)) {
            guard.setSpawnCenter(holder.regionId(), player.getLocation());
            MessageUtil.sendFeature(player, config, "spawn-center-set", "{region}", holder.regionId());
            gui.openMain(player, holder.regionId());
            return;
        }

        if ("type".equals(action)) {
            GuardZoneType type = guard.cycleRegionType(holder.regionId());
            if (type != null) {
                MessageUtil.sendFeature(player, config, "type-changed",
                        "{region}", holder.regionId(), "{type}", type.displayName());
            }
            gui.openMain(player, holder.regionId());
            return;
        }

        boolean enabled = guard.toggleSetting(holder.regionId(), action);
        String messageKey = messageKeyFor(action, enabled);
        if (messageKey != null) {
            MessageUtil.sendFeature(player, config, messageKey, "{region}", holder.regionId());
        }
        if (holder.guiType() == GuardRegionSettingsHolder.GuiType.CUSTOM) {
            gui.openCustom(player, holder.regionId());
        } else {
            gui.openMain(player, holder.regionId());
        }
    }

    private String messageKeyFor(String action, boolean enabled) {
        return switch (action) {
            case "double-jump" -> enabled ? "double-jump-enabled" : "double-jump-disabled";
            case "spawn-effect" -> enabled ? "spawn-effect-enabled" : "spawn-effect-disabled";
            case "zone-notify" -> enabled ? "zone-notify-enabled" : "zone-notify-disabled";
            case "mob-spawn" -> enabled ? "mob-spawn-enabled" : "mob-spawn-disabled";
            case "hunger-loss" -> enabled ? "hunger-loss-enabled" : "hunger-loss-disabled";
            case "island-fall-protection" -> enabled ? "island-fall-protection-enabled" : "island-fall-protection-disabled";
            default -> enabled ? "flag-allowed" : "flag-denied";
        };
    }
}
