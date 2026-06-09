package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.settings.AdminSettingsHolder;
import net.rarsmp.rarutils.util.MessageDelivery;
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
        int previousSlot = controlSlot(config, "previous-page", 45);
        int infoSlot = controlSlot(config, "information", 49);
        int nextSlot = controlSlot(config, "next-page", 53);

        String settingKey = plugin.getAdminSettingsGuiService().settingKeyForPage(holder.page());
        int mainSlot = settingMainSlot(config);
        int statusSlot = settingKey != null ? plugin.getAdminSettingsGuiService().settingStatusSlot(settingKey) : -1;

        if (slot == infoSlot || slot == mainSlot) {
            return;
        }

        if (slot != previousSlot && slot != nextSlot && slot != statusSlot) {
            return;
        }

        SoundUtil.play(player, config, "ui-click");

        if (slot == previousSlot && holder.page() > 0) {
            SoundUtil.play(player, config, "page-turn");
            plugin.getAdminSettingsGuiService().open(player, holder.page() - 1);
            return;
        }
        if (slot == nextSlot && hasNextPage(holder)) {
            SoundUtil.play(player, config, "page-turn");
            plugin.getAdminSettingsGuiService().open(player, holder.page() + 1);
            return;
        }
        if (slot == statusSlot && settingKey != null) {
            toggleSetting(player, settingKey, holder.page());
        }
    }

    private void toggleSetting(Player player, String settingKey, int page) {
        FileConfiguration config = plugin.getAdminSettingsConfig();
        boolean enabled = plugin.getAdminSettingsService().toggle(player, settingKey);
        String messageKey = enabled ? settingKey + "-enabled" : settingKey + "-disabled";
        sendToggleMessage(player, config, messageKey);
        plugin.getAdminSettingsGuiService().open(player, page);
    }

    private void sendToggleMessage(Player player, FileConfiguration config, String messageKey) {
        ConfigurationSection messageSection = config.getConfigurationSection("messages." + messageKey);
        String prefix = config.getString("prefix", "&#FF0000&lADMIN &#888888▶");
        String body = messageSection != null
                ? messageSection.getString("message", "{prefix} &fSetting updated.")
                : "{prefix} &fSetting updated.";
        MessageDelivery delivery = messageSection != null
                ? MessageDelivery.fromConfig(messageSection.getString("delivery", "ACTIONBAR"))
                : MessageDelivery.ACTIONBAR;
        MessageUtil.sendPrefixed(player, prefix, body, delivery);
    }

    private boolean hasNextPage(AdminSettingsHolder holder) {
        int total = plugin.getAdminSettingsConfig().getStringList("gui.pages").size();
        return holder.page() + 1 < Math.max(1, total);
    }

    private int controlSlot(FileConfiguration config, String key, int fallback) {
        ConfigurationSection section = config.getConfigurationSection("gui.controls." + key);
        return section != null ? section.getInt("slot", fallback) : fallback;
    }

    private int settingMainSlot(FileConfiguration config) {
        var slots = config.getIntegerList("gui.settings-slots");
        return slots.isEmpty() ? 10 : slots.get(0);
    }
}
