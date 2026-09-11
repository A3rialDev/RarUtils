package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.gui.SettingsGuiLayout;
import net.rarsmp.rarutils.settings.AdminSettingsHolder;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;

public final class AdminSettingsListener implements Listener {

    private final RarUtils plugin;

    public AdminSettingsListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof AdminSettingsHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        event.setCancelled(true);

        FileConfiguration config = plugin.getAdminSettingsConfig();
        int slot = event.getSlot();
        int previousSlot = controlSlot(config, "previous-page", 30);
        int infoSlot = controlSlot(config, "information", 31);
        int nextSlot = controlSlot(config, "next-page", 32);

        String settingKey = plugin.getAdminSettingsGuiService().settingKeyForSlot(holder.page(), slot);

        if (slot == infoSlot) {
            return;
        }

        if (slot == net.rarsmp.rarutils.gui.AdminSettingsGuiService.NPC_COUNT_SLOT
                && plugin.getSpoofPlayerService() != null) {
            SoundUtil.play(player, config, "ui-click");
            int step = event.isShiftClick() ? 25 : 5;
            if (event.isRightClick()) {
                step = -step;
            }
            var spoof = plugin.getSpoofPlayerService();
            spoof.setNpcMax(spoof.getNpcMax() + step);
            reopen(player, holder, holder.page());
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

    private void reopen(Player player, AdminSettingsHolder holder, int page) {
        plugin.getAdminSettingsGuiService().open(
                player,
                holder.editingOther() ? holder.resolveTarget(player) : null,
                holder.editingOther() ? holder.resolveTargetName(player) : null,
                page);
    }

    private void toggleSetting(Player player, AdminSettingsHolder holder, String settingKey, int page) {
        FileConfiguration config = plugin.getAdminSettingsConfig();
        boolean enabled = plugin.getAdminSettingsService().toggle(holder.resolveTarget(player), settingKey);
        String messageKey = enabled ? settingKey + "-enabled" : settingKey + "-disabled";
        MessageUtil.sendSettingToggle(player, config.getString("prefix", "&#FF0000&lADMIN &#888888▶"),
                enabled, config, messageKey);
        reopen(player, holder, page);
    }

    private boolean hasNextPage(AdminSettingsHolder holder) {
        return holder.page() + 1 < SettingsGuiLayout.totalPages(plugin.getAdminSettingsConfig());
    }

    private int controlSlot(FileConfiguration config, String key, int fallback) {
        ConfigurationSection section = config.getConfigurationSection("gui.controls." + key);
        return section != null ? section.getInt("slot", fallback) : fallback;
    }

}
