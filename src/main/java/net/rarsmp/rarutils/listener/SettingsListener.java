package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.settings.SettingsHolder;
import net.rarsmp.rarutils.util.MessageDelivery;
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
        int previousSlot = controlSlot(config, "previous-page", 45);
        int infoSlot = controlSlot(config, "information", 49);
        int nextSlot = controlSlot(config, "next-page", 53);

        String settingKey = plugin.getSettingsGuiService().settingKeyForPage(holder.page());
        int mainSlot = settingKey != null ? plugin.getSettingsGuiService().settingMainSlot(settingKey) : -1;
        int statusSlot = settingKey != null ? plugin.getSettingsGuiService().settingStatusSlot(settingKey) : -1;

        if (slot == infoSlot || slot == mainSlot) {
            return;
        }

        if (slot != previousSlot && slot != nextSlot && slot != statusSlot) {
            return;
        }

        SoundUtil.play(player, config, "ui-click");

        if (slot == previousSlot && holder.page() > 0) {
            SoundUtil.play(player, config, "page-turn");
            plugin.getSettingsGuiService().open(player, holder.page() - 1);
            return;
        }
        if (slot == nextSlot && hasNextPage(holder)) {
            SoundUtil.play(player, config, "page-turn");
            plugin.getSettingsGuiService().open(player, holder.page() + 1);
            return;
        }
        if (slot == statusSlot && settingKey != null) {
            toggleSetting(player, settingKey, holder.page());
        }
    }

    private void toggleSetting(Player player, String settingKey, int page) {
        FileConfiguration config = plugin.getSettingsConfig();

        boolean enabled = plugin.getPlayerSettingsService().toggle(player, settingKey);

        String messageKey = enabled ? settingKey + "-enabled" : settingKey + "-disabled";
        sendToggleMessage(player, config, settingKey, messageKey);

        plugin.getSettingsGuiService().open(player, page);
    }

    private void sendToggleMessage(Player player, FileConfiguration config, String settingKey, String messageKey) {
        ConfigurationSection messageSection = config.getConfigurationSection("messages." + messageKey);
        String prefix = plugin.getSettingsGuiService().prefixForSetting(settingKey);
        String body = messageSection != null
                ? messageSection.getString("message", "{prefix} &fSetting updated.")
                : "{prefix} &fSetting updated.";
        MessageDelivery delivery = messageSection != null
                ? MessageDelivery.fromConfig(messageSection.getString("delivery", "BOTH"))
                : MessageDelivery.BOTH;
        MessageUtil.sendPrefixed(player, prefix, body, delivery);
    }

    private boolean hasNextPage(SettingsHolder holder) {
        int total = plugin.getSettingsConfig().getStringList("gui.pages").size();
        return holder.page() + 1 < Math.max(1, total);
    }

    private int controlSlot(FileConfiguration config, String key, int fallback) {
        ConfigurationSection section = config.getConfigurationSection("gui.controls." + key);
        return section != null ? section.getInt("slot", fallback) : fallback;
    }
}
