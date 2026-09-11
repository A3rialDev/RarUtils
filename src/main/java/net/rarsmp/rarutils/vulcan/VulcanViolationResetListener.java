package net.rarsmp.rarutils.vulcan;

import org.bukkit.event.server.BroadcastMessageEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginEnableEvent;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.util.Locale;

/**
 * Disables Vulcan's periodic global violation reset and suppresses its broadcast if it still fires.
 */
public final class VulcanViolationResetListener implements Listener {

    private final RarUtils plugin;

    public VulcanViolationResetListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void applyVulcanConfig() {
        VulcanIntegrationService integration = plugin.getVulcanIntegrationService();
        if (integration == null || !integration.enabled()) {
            return;
        }
        if (!integration.getConfig().getBoolean("disable-violation-reset", true)) {
            return;
        }
        Plugin vulcan = plugin.getServer().getPluginManager().getPlugin("Vulcan");
        if (vulcan == null || !vulcan.isEnabled()) {
            return;
        }
        File configFile = new File(vulcan.getDataFolder(), "config.yml");
        if (!configFile.isFile()) {
            return;
        }
        YamlConfiguration vulcanConfig = YamlConfiguration.loadConfiguration(configFile);
        boolean changed = false;
        if (vulcanConfig.getBoolean("violation-reset.enabled", true)) {
            vulcanConfig.set("violation-reset.enabled", false);
            changed = true;
        }
        if (vulcanConfig.getBoolean("violation-reset.message-enabled", true)) {
            vulcanConfig.set("violation-reset.message-enabled", false);
            changed = true;
        }
        if (!changed) {
            return;
        }
        try {
            vulcanConfig.save(configFile);
            plugin.getLogger().info("Vulcan integration: disabled global violation-reset in Vulcan config.yml");
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not update Vulcan config.yml: " + ex.getMessage());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBroadcast(BroadcastMessageEvent event) {
        VulcanIntegrationService integration = plugin.getVulcanIntegrationService();
        if (integration == null || !integration.enabled()) {
            return;
        }
        if (!integration.getConfig().getBoolean("disable-violation-reset", true)) {
            return;
        }
        String plain = PlainTextComponentSerializer.plainText().serialize(event.message()).toLowerCase(Locale.ROOT);
        if (plain.contains("violations for all") && plain.contains("reset")) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPluginEnable(PluginEnableEvent event) {
        if ("Vulcan".equalsIgnoreCase(event.getPlugin().getName())) {
            applyVulcanConfig();
        }
    }
}
