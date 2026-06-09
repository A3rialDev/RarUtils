package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.security.SecurityUtil;
import net.rarsmp.rarutils.settings.DevSettingsHolder;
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

public final class DevSettingsListener implements Listener {

    private final RarUtils plugin;

    public DevSettingsListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof DevSettingsHolder)) {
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
        if (slot == plugin.getDevSettingsGuiService().informationSlot()) {
            return;
        }

        Map<Integer, String> statusSlots = plugin.getDevSettingsGuiService().statusSlots();
        String settingKey = statusSlots.get(slot);
        if (settingKey == null) {
            return;
        }

        FileConfiguration config = plugin.getDevSettingsConfig();
        SoundUtil.play(player, config, "ui-click");
        boolean enabled = plugin.getDevSettingsService().toggle(player, settingKey);
        if (SecurityUtil.DEV_BYPASS_SETTING.equals(settingKey) && plugin.getObfuscationService() != null) {
            plugin.getObfuscationService().revealPlayer(player);
        }
        String messageKey = enabled ? settingKey + "-enabled" : settingKey + "-disabled";
        sendToggleMessage(player, config, messageKey);
        plugin.getDevSettingsGuiService().open(player);
    }

    private void sendToggleMessage(Player player, FileConfiguration config, String messageKey) {
        ConfigurationSection messageSection = config.getConfigurationSection("messages." + messageKey);
        String prefix = config.getString("prefix", "&#a855f7&lDEV &#888888▶");
        String body = messageSection != null
                ? messageSection.getString("message", "{prefix} &fSetting updated.")
                : "{prefix} &fSetting updated.";
        MessageDelivery delivery = messageSection != null
                ? MessageDelivery.fromConfig(messageSection.getString("delivery", "ACTIONBAR"))
                : MessageDelivery.ACTIONBAR;
        MessageUtil.sendPrefixed(player, prefix, body, delivery);
    }
}
