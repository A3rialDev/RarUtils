package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.settings.StaffSettingsHolder;
import net.rarsmp.rarutils.util.MessageDelivery;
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
        int previousSlot = controlSlot(config, "previous-page", 45);
        int infoSlot = controlSlot(config, "information", 49);
        int nextSlot = controlSlot(config, "next-page", 53);

        String settingKey = plugin.getStaffSettingsGuiService().settingKeyForPage(holder.page());
        int mainSlot = 10;
        int statusSlot = settingKey != null ? plugin.getStaffSettingsGuiService().settingStatusSlot(settingKey) : -1;

        if (slot == infoSlot || slot == mainSlot) {
            return;
        }

        if (slot != previousSlot && slot != nextSlot && slot != statusSlot) {
            return;
        }

        SoundUtil.play(player, config, "ui-click");

        if (slot == previousSlot && holder.page() > 0) {
            SoundUtil.play(player, config, "page-turn");
            plugin.getStaffSettingsGuiService().open(player, holder.page() - 1);
            return;
        }
        if (slot == nextSlot && hasNextPage(holder)) {
            SoundUtil.play(player, config, "page-turn");
            plugin.getStaffSettingsGuiService().open(player, holder.page() + 1);
            return;
        }
        if (slot == statusSlot && settingKey != null) {
            toggleSetting(player, settingKey, holder.page());
        }
    }

    private void toggleSetting(Player player, String settingKey, int page) {
        FileConfiguration config = plugin.getStaffSettingsConfig();
        boolean enabled = plugin.getStaffSettingsService().toggle(player, settingKey);
        if ("vanish-see".equals(settingKey) && plugin.getFeatureManager().isEnabled("vanish")) {
            plugin.getVanishService().refreshViewer(player);
        }
        String messageKey = enabled ? settingKey + "-enabled" : settingKey + "-disabled";
        sendToggleMessage(player, config, messageKey);
        plugin.getStaffSettingsGuiService().open(player, page);
    }

    private void sendToggleMessage(Player player, FileConfiguration config, String messageKey) {
        ConfigurationSection messageSection = config.getConfigurationSection("messages." + messageKey);
        String prefix = config.getString("prefix", "&#2ba9fb&lSTAFF &#888888▶");
        String body = messageSection != null
                ? messageSection.getString("message", "{prefix} &fSetting updated.")
                : "{prefix} &fSetting updated.";
        MessageDelivery delivery = messageSection != null
                ? MessageDelivery.fromConfig(messageSection.getString("delivery", "ACTIONBAR"))
                : MessageDelivery.ACTIONBAR;
        MessageUtil.sendPrefixed(player, prefix, body, delivery);
    }

    private boolean hasNextPage(StaffSettingsHolder holder) {
        int total = plugin.getStaffSettingsConfig().getStringList("gui.pages").size();
        return holder.page() + 1 < Math.max(1, total);
    }

    private int controlSlot(FileConfiguration config, String key, int fallback) {
        ConfigurationSection section = config.getConfigurationSection("gui.controls." + key);
        return section != null ? section.getInt("slot", fallback) : fallback;
    }
}
