package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.gui.SettingsGuiLayout;
import net.rarsmp.rarutils.settings.SettingsHolder;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;

public final class SettingsListener implements Listener {

    private final RarUtils plugin;

    public SettingsListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof SettingsHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        event.setCancelled(true);

        FileConfiguration config = plugin.getSettingsConfig();
        int slot = event.getSlot();
        int previousSlot = controlSlot(config, "previous-page", 48);
        int infoSlot = controlSlot(config, "information", 49);
        int nextSlot = controlSlot(config, "next-page", 50);

        String settingKey = plugin.getSettingsGuiService().settingKeyForSlot(holder.page(), slot);

        if (slot == infoSlot) {
            return;
        }

        if (slot != previousSlot && slot != nextSlot && settingKey == null) {
            return;
        }
        if (!GuiUtil.hasTopInventoryItem(event)) {
            return;
        }

        SoundUtil.play(player, config, "ui-click");

        if (slot == previousSlot && holder.page() > 0) {
            SoundUtil.play(player, config, "page-turn");
            reopen(player, holder, holder.page() - 1);
            return;
        }
        if (slot == nextSlot && hasNextPage(holder)) {
            SoundUtil.play(player, config, "page-turn");
            reopen(player, holder, holder.page() + 1);
            return;
        }
        if (settingKey != null) {
            toggleSetting(player, holder, settingKey, holder.page());
        }
    }

    private void reopen(Player player, SettingsHolder holder, int page) {
        plugin.getSettingsGuiService().open(
                player,
                holder.editingOther() ? holder.resolveTarget(player) : null,
                holder.editingOther() ? holder.resolveTargetName(player) : null,
                page);
    }

    private void toggleSetting(Player player, SettingsHolder holder, String settingKey, int page) {
        FileConfiguration config = plugin.getSettingsConfig();

        boolean enabled = plugin.getPlayerSettingsService().toggle(holder.resolveTarget(player), settingKey);

        String messageKey = enabled ? settingKey + "-enabled" : settingKey + "-disabled";
        MessageUtil.sendSettingToggle(player, plugin.getSettingsGuiService().prefixForSetting(settingKey),
                enabled, config, messageKey);

        if ("scoreboards".equals(settingKey) && plugin.getTabService() != null) {
            plugin.getTabService().setScoreboardVisible(player, enabled);
        }
        if (plugin.getNameTagService() instanceof net.rarsmp.rarutils.nametag.NameTagService nameTagService) {
            if ("nametag-visibility".equals(settingKey)) {
                nameTagService.refreshSelfVisibility(player);
            }
            if ("name-scrambling".equals(settingKey)) {
                nameTagService.refreshAppearance(player);
            }
        }
        if ("random-coords".equals(settingKey) && plugin.getRandomCoordsService() != null) {
            if (enabled) {
                plugin.getRandomCoordsService().refreshOffset(player);
            } else {
                plugin.getRandomCoordsService().clear(player.getUniqueId());
            }
        }
        if (("tpauto".equals(settingKey) || "teleport-request".equals(settingKey))
                && plugin.getTpaRequestService() != null) {
            Player target = plugin.getServer().getPlayer(holder.resolveTarget(player));
            if (target != null && target.isOnline()) {
                plugin.getTpaRequestService().toggleAutoAccept(target, enabled);
            } else {
                plugin.getTpaRequestService().setAutoAccept(holder.resolveTarget(player), enabled);
            }
            // Keep both setting keys in sync for backward compatibility.
            plugin.getPlayerSettingsService().setEnabled(holder.resolveTarget(player), "tpauto", enabled);
            plugin.getPlayerSettingsService().setEnabled(holder.resolveTarget(player), "teleport-request", enabled);
        }

        plugin.getSettingsGuiService().open(
                player,
                holder.editingOther() ? holder.resolveTarget(player) : null,
                holder.editingOther() ? holder.resolveTargetName(player) : null,
                page);
    }

    private boolean hasNextPage(SettingsHolder holder) {
        return holder.page() + 1 < SettingsGuiLayout.totalPages(plugin.getSettingsConfig());
    }

    private int controlSlot(FileConfiguration config, String key, int fallback) {
        ConfigurationSection section = config.getConfigurationSection("gui.controls." + key);
        return section != null ? section.getInt("slot", fallback) : fallback;
    }
}
