package net.rarsmp.rarutils.punish;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.ConfigLoader;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Escalates mute/ban durations based on how many times a player has received that punishment type before.
 */
public final class PunishmentEscalationService {

    private static final List<String> DEFAULT_MUTE_LADDER = List.of("1h", "6h", "1d", "3d", "7d", "30d", "perm");
    private static final List<String> DEFAULT_BAN_LADDER = List.of("12h", "1d", "3d", "7d", "30d", "perm");
    private static final List<String> DEFAULT_VOICE_INSULT_LADDER = List.of("1h", "3h", "6h", "1d", "3d", "7d", "perm");

    private final RarUtils plugin;
    private FileConfiguration punishConfig;

    public PunishmentEscalationService(RarUtils plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        punishConfig = ConfigLoader.load(plugin, "utils/gameplay/punish.yml");
    }

    public long resolveExpiresAt(UUID playerId, PunishType type, long presetDefaultExpiresAt, String durationOverride) {
        if (durationOverride != null && !durationOverride.isBlank()) {
            return Punishment.parseDuration(durationOverride);
        }
        if (type != PunishType.MUTE && type != PunishType.BAN) {
            return presetDefaultExpiresAt;
        }
        if (!punishConfig.getBoolean("escalation.enabled", true)) {
            return presetDefaultExpiresAt;
        }
        List<String> ladder = ladderFor(type);
        if (ladder.isEmpty()) {
            return presetDefaultExpiresAt;
        }
        int index = plugin.getPunishmentManager().countIssuedPunishments(playerId, type);
        return Punishment.parseDuration(ladder.get(Math.min(index, ladder.size() - 1)));
    }

    public long resolveVoiceInsultExpiresAt(UUID playerId) {
        FileConfiguration voiceConfig = plugin.getVoiceModerationConfig();
        List<String> ladder = voiceConfig == null
                ? DEFAULT_VOICE_INSULT_LADDER
                : voiceConfig.getStringList("insult-filter.mute-duration-ladder");
        if (ladder.isEmpty()) {
            ladder = DEFAULT_VOICE_INSULT_LADDER;
        }
        String insultReason = voiceInsultMuteReason(voiceConfig);
        int index = plugin.getPunishmentManager().countIssuedPunishments(playerId, PunishType.MUTE, insultReason);
        // Include legacy reason so existing mutes still escalate correctly.
        if (index == 0 && !"Voice insult".equalsIgnoreCase(insultReason)) {
            index = plugin.getPunishmentManager().countIssuedPunishments(playerId, PunishType.MUTE, "Voice insult");
        }
        return Punishment.parseDuration(ladder.get(Math.min(index, ladder.size() - 1)));
    }

    private String voiceInsultMuteReason(FileConfiguration voiceConfig) {
        if (voiceConfig == null) {
            return "Insults";
        }
        String reason = voiceConfig.getString("insult-filter.mute-reason", "Insults");
        return reason == null || reason.isBlank() ? "Insults" : reason;
    }

    private List<String> ladderFor(PunishType type) {
        String key = "escalation." + type.name().toLowerCase(Locale.ROOT);
        List<String> ladder = punishConfig.getStringList(key);
        if (!ladder.isEmpty()) {
            return ladder;
        }
        return type == PunishType.BAN ? DEFAULT_BAN_LADDER : DEFAULT_MUTE_LADDER;
    }
}
