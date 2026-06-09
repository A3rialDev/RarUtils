package net.rarsmp.rarutils.rtp;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.file.FileConfiguration;

public final class RtpWorldToggleService {

    private final RarUtils plugin;

    public RtpWorldToggleService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public boolean isEnabled(RtpTargetWorld type) {
        FileConfiguration config = plugin.getRtpConfig();
        return config.getBoolean("gui.items." + type.configKey() + ".enabled", true);
    }

    public boolean isRestrictionEnabled(RtpTargetWorld type) {
        FileConfiguration config = plugin.getRtpConfig();
        return config.getBoolean("gui.items." + type.configKey() + ".restriction-to-enter", true);
    }

    public String fallbackWorld(RtpTargetWorld type) {
        FileConfiguration config = plugin.getRtpConfig();
        return config.getString("gui.items." + type.configKey() + ".fallback-world", "world");
    }
}
