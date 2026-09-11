package net.rarsmp.rarutils.stats;

import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.ConfigLoader;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

public final class KillstreakService {

    private final RarUtils plugin;
    private FileConfiguration config;

    public KillstreakService(RarUtils plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        config = ConfigLoader.load(plugin, "utils/gameplay/killstreak.yml");
    }

    public FileConfiguration config() {
        return config;
    }

    public void handleKill(Player killer, int streak) {
        if (!config.getBoolean("enabled", true) || killer == null || streak <= 0) {
            return;
        }
        int interval = Math.max(1, config.getInt("milestone-interval", 10));
        if (streak % interval != 0) {
            return;
        }
        broadcastMilestone(killer, streak);
    }

    private void broadcastMilestone(Player killer, int streak) {
        ConfigurationSection section = config.getConfigurationSection("messages.milestone");
        if (section == null) {
            return;
        }
        String prefix = TextUtil.normalizePrefix(config.getString("prefix", "&#E11B34&lKILLSTREAK &#888888▶ &#FF0000🗡"));
        String body = section.getString("message",
                "{prefix} &#FFFFFF{player} &#E11B34got a &#FF0000{streak} &#E11B34kill streak!");
        body = body.replace("{prefix}", prefix)
                .replace("{player}", killer.getName())
                .replace("{streak}", String.valueOf(streak));

        Component message = TextUtil.parse(body);
        Component spacer = Component.empty();
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (plugin.getPlayerSettingsService() != null
                    && !plugin.getPlayerSettingsService().getBooleanOrDefault(online, "killstreak-messages", true)) {
                continue;
            }
            online.sendMessage(spacer);
            online.sendMessage(message);
            online.sendMessage(spacer);
        }
    }
}
