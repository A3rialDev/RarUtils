package net.rarsmp.rarutils.punish;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.ConfigLoader;
import net.rarsmp.rarutils.util.ChatUtils;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.List;
import java.util.StringJoiner;

/**
 * Centralised punishment message and sound manager.
 * All text, screen layouts and sounds are driven by configs/punish/punish-messages.yml.
 */
public class PunishMessageService {
    // Disconnect/kick screen text uses a narrower render area than chat.
    private static final int CHAT_CENTER_PX = 92;

    private final RarUtils plugin;
    private FileConfiguration config;

    public PunishMessageService(RarUtils plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        config = ConfigLoader.load(plugin, "utils/gameplay/punish-messages.yml");
    }

    public FileConfiguration config() {
        return config;
    }

    // ---- Message helpers ----

    /**
     * Returns a raw colourised string from config with {placeholder} substitution.
     * kvPairs: alternating key, value. E.g. get("...", "player","Steve", "reason","Hacks")
     */
    public String get(String path, Object... kvPairs) {
        String msg = config.getString(path, "");
        if ("prefix".equals(path)) {
            msg = net.rarsmp.rarutils.util.TextUtil.normalizePrefix(msg);
        }
        return applyPlaceholders(msg, kvPairs);
    }

    /** Returns a colourised Adventure Component for a single-line config key. */
    public Component getComponent(String path, Object... kvPairs) {
        return ChatUtils.colorize(get(path, kvPairs));
    }

    /**
     * Builds a multi-line Component from a list at {@code linesPath}.
     * The parent section may optionally contain a {@code separator} key whose value
     * is injected into any line containing the literal "{separator}".
     */
    public Component getScreenComponent(String linesPath, Object... kvPairs) {
        String parentPath = linesPath.contains(".")
                ? linesPath.substring(0, linesPath.lastIndexOf('.'))
                : linesPath;
        String sep = config.getString(parentPath + ".separator", "");

        List<String> lines = config.getStringList(linesPath);
        StringJoiner sj = new StringJoiner("\n");
        for (String line : lines) {
            String processed = line.replace("{separator}", sep);
            processed = applyPlaceholders(processed, kvPairs);
            if (processed.startsWith("<center>")) {
                processed = centerLegacyLine(processed.substring("<center>".length()));
            } else if (processed.startsWith("<center-left>")) {
                processed = centerLeftLegacyLine(processed.substring("<center-left>".length()), 20);
            }
            sj.add(processed);
        }
        return ChatUtils.colorize(sj.toString());
    }

    // ---- Sound helpers ----

    /** Plays a named sound from the sounds.* section to a specific player. */
    public void playSound(Player player, String soundKey) {
        if (!config.getBoolean("sounds.enabled", true)) return;
        ConfigurationSection sec = config.getConfigurationSection("sounds." + soundKey);
        if (sec == null) return;
        String name   = sec.getString("sound", "UI_BUTTON_CLICK");
        float volume  = (float) sec.getDouble("volume", 1.0);
        float pitch   = (float) sec.getDouble("pitch", 1.0);
        try {
            Sound sound = Sound.valueOf(name);
            player.playSound(player.getLocation(), sound, volume, pitch);
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("[PunishMessages] Invalid sound key '" + soundKey + "': " + name);
        }
    }

    /** Plays a sound to every online player that has {@code rarutils.punish.use}. */
    public void playSoundToStaff(String soundKey) {
        Bukkit.getOnlinePlayers().stream()
              .filter(p -> p.hasPermission("rarutils.punish.use"))
              .forEach(p -> playSound(p, soundKey));
    }

    // ---- Broadcast helper ----

    /**
     * Sends a punishment message to staff with {@code rarutils.punish.use}.
     */
    public void broadcast(String messagePath, Object... kvPairs) {
        broadcastToStaff(messagePath, kvPairs);
    }

    /** Staff-only punishment announcements (e.g. mutes). */
    public void broadcastToStaff(String messagePath, Object... kvPairs) {
        Component comp = getComponent(messagePath, kvPairs);
        Bukkit.getOnlinePlayers().stream()
                .filter(p -> p.hasPermission("rarutils.punish.use"))
                .filter(this::wantsPunishmentAlerts)
                .forEach(p -> p.sendMessage(comp));
        Bukkit.getConsoleSender().sendMessage(comp);
    }

    private boolean wantsPunishmentAlerts(Player player) {
        if (!plugin.getFeatureManager().isEnabled("staffsettings")
                || plugin.getStaffSettingsService() == null) {
            return true;
        }
        return plugin.getStaffSettingsService().wantsAlert(player, "punishment-alerts");
    }

    /** Server-wide punishment announcements (e.g. bans). */
    public void broadcastToAll(String messagePath, Object... kvPairs) {
        Component comp = getComponent(messagePath, kvPairs);
        Bukkit.getOnlinePlayers().forEach(p -> p.sendMessage(comp));
        Bukkit.getConsoleSender().sendMessage(comp);
    }

    // ---- Accessors ----

    public FileConfiguration getConfig() { return config; }

    // ---- Internal ----

    private String applyPlaceholders(String msg, Object... kvPairs) {
        String emoji = config.getString("emoji", "<emoji>");
        String prefix = config.getString("prefix", "&c&lPUNISH {emoji} &8⏭ &r");
        prefix = prefix.replace("{emoji}", emoji).replace("<emoji>", emoji);
        msg = msg.replace("{emoji}", emoji).replace("<emoji>", emoji);
        msg = msg.replace("{prefix}", prefix);
        msg = msg.replace("{emoji}", emoji).replace("<emoji>", emoji);
        for (int i = 0; i + 1 < kvPairs.length; i += 2) {
            String key = String.valueOf(kvPairs[i]);
            String value = String.valueOf(kvPairs[i + 1]);
            msg = msg.replace("{" + key + "}", value);
            msg = msg.replace("<" + key + ">", value);
        }
        return msg;
    }

    private static String centerLegacyLine(String text) {
        if (text == null || text.isEmpty()) return "";

        int messagePxSize = 0;
        boolean previousCode = false;
        boolean bold = false;
        for (char c : text.toCharArray()) {
            if (c == '&') {
                previousCode = true;
                continue;
            }
            if (previousCode) {
                previousCode = false;
                if (c == 'l' || c == 'L') {
                    bold = true;
                    continue;
                }
                if (c == 'r' || c == 'R') {
                    bold = false;
                    continue;
                }
                if (isColorCode(c) || c == 'o' || c == 'n' || c == 'm' || c == 'k') {
                    continue;
                }
            }
            messagePxSize += defaultFontWidth(c) + (bold ? 1 : 0);
            messagePxSize++;
        }

        int halved = messagePxSize / 2;
        int toCompensate = CHAT_CENTER_PX - halved;
        int spaceLength = defaultFontWidth(' ') + 1;
        int compensated = 0;
        StringBuilder sb = new StringBuilder();
        while (compensated < toCompensate) {
            sb.append(' ');
            compensated += spaceLength;
        }
        sb.append(text);
        return sb.toString();
    }

    private static String centerLeftLegacyLine(String text, int spacesLeft) {
        String centered = centerLegacyLine(text);
        int trim = Math.max(0, spacesLeft);
        int i = 0;
        while (i < centered.length() && i < trim && centered.charAt(i) == ' ') {
            i++;
        }
        return centered.substring(i);
    }

    private static boolean isColorCode(char c) {
        return (c >= '0' && c <= '9')
                || (c >= 'a' && c <= 'f')
                || (c >= 'A' && c <= 'F');
    }

    private static int defaultFontWidth(char c) {
        return switch (c) {
            case 'i', '!', '|', 'l', ',', '.', ':', ';', '\'' -> 1;
            case '"', '(', ')', '[', ']', '{', '}', 't', 'I' -> 3;
            case ' ', '`' -> 3;
            case '@', '~' -> 7;
            default -> 5;
        };
    }
}
