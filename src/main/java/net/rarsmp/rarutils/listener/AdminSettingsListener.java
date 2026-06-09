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

import java.util.Map;

public final class AdminSettingsListener implements Listener {

    private final RarUtils plugin;

    public AdminSettingsListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof AdminSettingsHolder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        event.setCancelled(true);

        int slot = event.getSlot();
        if (slot == plugin.getAdminSettingsGuiService().informationSlot()) {
            return;
        }

        Map<Integer, String> statusSlots = plugin.getAdminSettingsGuiService().statusSlots();
        String settingKey = statusSlots.get(slot);
        if (settingKey == null) {
            return;
        }

        FileConfiguration config = plugin.getAdminSettingsConfig();
        SoundUtil.play(player, config, "ui-click");
        boolean enabled = plugin.getAdminSettingsService().toggle(player, settingKey);
        String messageKey = enabled ? settingKey + "-enabled" : settingKey + "-disabled";
        sendToggleMessage(player, config, messageKey);
        plugin.getAdminSettingsGuiService().open(player);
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
}
