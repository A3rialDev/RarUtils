package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.gui.SettingsGuiLayout;
import net.rarsmp.rarutils.security.SecurityUtil;
import net.rarsmp.rarutils.settings.DevSettingsHolder;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.MessageDelivery;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;

public final class DevSettingsListener implements Listener {

    private final RarUtils plugin;

    public DevSettingsListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof DevSettingsHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        event.setCancelled(true);

        FileConfiguration config = plugin.getDevSettingsConfig();
        int slot = event.getSlot();
        int previousSlot = controlSlot(config, "previous-page", 30);
        int infoSlot = controlSlot(config, "information", 31);
        int nextSlot = controlSlot(config, "next-page", 32);

        String settingKey = plugin.getDevSettingsGuiService().settingKeyForSlot(holder.page(), slot);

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

    private void reopen(Player player, DevSettingsHolder holder, int page) {
        plugin.getDevSettingsGuiService().open(
                player,
                holder.editingOther() ? holder.resolveTarget(player) : null,
                holder.editingOther() ? holder.resolveTargetName(player) : null,
                page);
    }

    private void toggleSetting(Player player, DevSettingsHolder holder, String settingKey, int page) {
        FileConfiguration config = plugin.getDevSettingsConfig();
        java.util.UUID targetId = holder.resolveTarget(player);
        boolean enabled = plugin.getDevSettingsService().toggle(targetId, settingKey);
        if (SecurityUtil.DEV_BYPASS_SETTING.equals(settingKey)) {
            Player target = plugin.getServer().getPlayer(targetId);
            if (target != null) {
                if (plugin.getObfuscationService() != null) {
                    plugin.getObfuscationService().revealPlayer(target);
                }
                if (plugin.getAntiFreecamService() != null) {
                    if (enabled || !plugin.getAntiFreecamService().strictChunkLoadingEnabled()) {
                        plugin.getAntiFreecamService().resetPlayerSettings(target);
                    } else {
                        plugin.getAntiFreecamService().applyPlayerSettings(target);
                    }
                }
            }
        }
        String messageKey = enabled ? settingKey + "-enabled" : settingKey + "-disabled";
        MessageUtil.sendSettingToggle(player, config.getString("prefix", "&#a855f7&lDEV &#888888▶"), enabled, config, messageKey);
        reopen(player, holder, page);
    }

    private boolean hasNextPage(DevSettingsHolder holder) {
        return holder.page() + 1 < SettingsGuiLayout.totalPages(plugin.getDevSettingsConfig());
    }

    private int controlSlot(FileConfiguration config, String key, int fallback) {
        ConfigurationSection section = config.getConfigurationSection("gui.controls." + key);
        return section != null ? section.getInt("slot", fallback) : fallback;
    }

}
