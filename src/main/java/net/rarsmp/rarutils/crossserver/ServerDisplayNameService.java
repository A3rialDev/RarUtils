package net.rarsmp.rarutils.crossserver;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public final class ServerDisplayNameService {

    private static final Pattern COLOR_PATTERN = Pattern.compile("(?i)(?:&#[0-9a-f]{6}|#[0-9a-f]{6}|&[0-9a-fklmnorx])");

    private final RarUtils plugin;
    private final Map<String, String> labelsByServerId = new HashMap<>();

    public ServerDisplayNameService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void reload() {
        labelsByServerId.clear();
        indexRtp(plugin.getRtpConfig());
        indexSpawn(plugin.getSpawnConfig());
        indexBorder(plugin.getBorderConfig());
        indexDatabase();
    }

    private void indexDatabase() {
        net.rarsmp.rarutils.service.DatabaseService db = plugin.getDatabaseService();
        if (db == null) return;
        // Register this server's own display name
        String serverId = db.getServerName();
        String displayName = db.getServerDisplayName();
        put(serverId, displayName);
        // Register any explicitly configured name mappings
        db.getServerDisplayNames().forEach(this::put);
    }

    public String resolve(String serverId) {
        if (serverId == null || serverId.isBlank()) {
            return "Unknown";
        }
        String mapped = labelsByServerId.get(serverId.toLowerCase(Locale.ROOT));
        if (mapped != null && !mapped.isBlank()) {
            return mapped;
        }
        return serverId;
    }

    public java.util.List<String> knownServerIds() {
        return labelsByServerId.keySet().stream().sorted().toList();
    }

    private void indexRtp(FileConfiguration config) {
        if (config == null) {
            return;
        }
        ConfigurationSection regions = config.getConfigurationSection("gui.items.overworld.cross-server-gui.regions");
        if (regions == null) {
            regions = config.getConfigurationSection("gui.items.overworld.sub-gui.regions");
        }
        if (regions != null) {
            for (String key : regions.getKeys(false)) {
                registerFromSection(regions.getConfigurationSection(key));
            }
        }
        ConfigurationSection items = config.getConfigurationSection("gui.items");
        if (items != null) {
            for (String key : items.getKeys(false)) {
                registerFromSection(items.getConfigurationSection(key));
            }
        }
    }

    private void indexSpawn(FileConfiguration config) {
        if (config == null) {
            return;
        }
        ConfigurationSection points = config.getConfigurationSection("points");
        if (points == null) {
            return;
        }
        for (String key : points.getKeys(false)) {
            ConfigurationSection point = points.getConfigurationSection(key);
            if (point == null) {
                continue;
            }
            registerFromSection(point);
            String display = stripColor(point.getString("enabled-item.name", point.getString("name")));
            ConfigurationSection sendTo = point.getConfigurationSection("send-to");
            if (sendTo != null && "SERVER".equalsIgnoreCase(sendTo.getString("type", sendTo.getString("TYPE")))) {
                put(sendTo.getString("target", sendTo.getString("TARGET")), display);
            }
        }
    }

    private void indexBorder(ConfigurationSection section) {
        if (section == null) {
            return;
        }
        ConfigurationSection links = section.getConfigurationSection("links");
        if (links == null) {
            return;
        }
        for (String key : links.getKeys(false)) {
            ConfigurationSection link = links.getConfigurationSection(key);
            if (link == null) {
                continue;
            }
            String server = link.getString("server");
            String display = link.getString("display-name", key);
            put(server, stripColor(display));
        }
    }

    private void registerFromSection(ConfigurationSection section) {
        if (section == null) {
            return;
        }
        ConfigurationSection sendTo = section.getConfigurationSection("send-to");
        if (sendTo == null) {
            return;
        }
        String type = sendTo.getString("type", sendTo.getString("TYPE", "WORLD"));
        if (!"SERVER".equalsIgnoreCase(type)) {
            return;
        }
        String target = sendTo.getString("target", sendTo.getString("TARGET"));
        String display = stripColor(section.getString("name", section.getString("display-name")));
        put(target, display);
    }

    private void put(String serverId, String displayName) {
        if (serverId == null || serverId.isBlank() || displayName == null || displayName.isBlank()) {
            return;
        }
        labelsByServerId.putIfAbsent(serverId.toLowerCase(Locale.ROOT), displayName.trim());
    }

    private static String stripColor(String input) {
        if (input == null) {
            return "";
        }
        return COLOR_PATTERN.matcher(input).replaceAll("").trim();
    }
}
