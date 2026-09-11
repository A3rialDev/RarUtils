package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.gui.SettingsGuiLayout;
import net.rarsmp.rarutils.settings.StaffSettingsHolder;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;

public final class StaffSettingsListener implements Listener {

    private final RarUtils plugin;

    public StaffSettingsListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof StaffSettingsHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        event.setCancelled(true);

        FileConfiguration config = plugin.getStaffSettingsConfig();
        int slot = event.getSlot();
        int previousSlot = controlSlot(config, "previous-page", 30);
        int infoSlot = controlSlot(config, "information", 22);
        int nextSlot = controlSlot(config, "next-page", 32);

        String settingKey = plugin.getStaffSettingsGuiService().settingKeyForSlot(holder.page(), slot);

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

    private void reopen(Player player, StaffSettingsHolder holder, int page) {
        plugin.getStaffSettingsGuiService().open(
                player,
                holder.editingOther() ? holder.resolveTarget(player) : null,
                holder.editingOther() ? holder.resolveTargetName(player) : null,
                page);
    }

    private void toggleSetting(Player player, StaffSettingsHolder holder, String settingKey, int page) {
        FileConfiguration config = plugin.getStaffSettingsConfig();
        boolean enabled = plugin.getStaffSettingsService().toggle(holder.resolveTarget(player), settingKey);
        if ("vanish-see".equals(settingKey) && plugin.getFeatureManager().isEnabled("vanish")) {
            Player target = plugin.getServer().getPlayer(holder.resolveTarget(player));
            if (target != null) {
                plugin.getVanishService().refreshViewer(target);
            }
            if (!holder.resolveTarget(player).equals(player.getUniqueId())) {
                plugin.getVanishService().refreshViewer(player);
            }
        }
        String messageKey = enabled ? settingKey + "-enabled" : settingKey + "-disabled";
        MessageUtil.sendSettingToggle(player, config.getString("prefix", "&#2ba9fb&lSTAFF &#888888▶"),
                enabled, config, messageKey);
        reopen(player, holder, page);
    }

    private boolean hasNextPage(StaffSettingsHolder holder) {
        return holder.page() + 1 < SettingsGuiLayout.totalPages(plugin.getStaffSettingsConfig());
    }

    private int controlSlot(FileConfiguration config, String key, int fallback) {
        ConfigurationSection section = config.getConfigurationSection("gui.controls." + key);
        return section != null ? section.getInt("slot", fallback) : fallback;
    }
}
