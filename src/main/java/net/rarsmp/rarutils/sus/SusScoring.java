package net.rarsmp.rarutils.sus;

import org.bukkit.configuration.file.FileConfiguration;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SusScoring {

    public enum RiskLevel {
        LOW, MODERATE, HIGH
    }

    private static final Pattern VL_COUNT = Pattern.compile("\\((\\d+)\\s*(?:VL|flags)?\\)", Pattern.CASE_INSENSITIVE);

    private SusScoring() {
    }

    public static int scoreForReason(FileConfiguration config, String reason) {
        if (reason == null || reason.isBlank()) {
            return 0;
        }
        int max = maxScore(config);
        String lower = reason.toLowerCase(Locale.ROOT);

        if (lower.startsWith("exploit:")) {
            return clamp(config.getInt("scoring.weights.exploit", 35), max);
        }
        if (lower.startsWith("exploitfixer:")) {
            return clamp(config.getInt("scoring.weights.exploitfixer", 35), max);
        }
        if (lower.contains("relog")) {
            return clamp(config.getInt("scoring.weights.relog", 25), max);
        }
        if (lower.contains("rtp leave") || lower.contains("rtp leave/rejoin")) {
            return clamp(config.getInt("scoring.weights.rtp", 30), max);
        }
        if (lower.contains("repetitive mining") || lower.contains("repetitive spawner")) {
            return clamp(config.getInt("scoring.weights.activity", 30), max);
        }

        Matcher matcher = VL_COUNT.matcher(reason);
        if (matcher.find()) {
            int count = Integer.parseInt(matcher.group(1));
            int perPoint = Math.max(1, config.getInt("scoring.weights.anticheat-per-point", 3));
            int cap = config.getInt("scoring.weights.anticheat-cap", 45);
            return clamp(Math.min(cap, count * perPoint), max);
        }

        if (lower.startsWith("voice mute") || lower.startsWith("voice:")) {
            return clamp(config.getInt("scoring.weights.voice-mute", 35), max);
        }

        if (lower.startsWith("vulcan")
                || lower.startsWith("grim")
                || lower.startsWith("matrix")
                || lower.startsWith("exploitfixer")
                || lower.startsWith("anticheat")) {
            return clamp(config.getInt("scoring.weights.anticheat-flag", 20), max);
        }

        return clamp(config.getInt("scoring.weights.default", 15), max);
    }

    public static int totalScore(FileConfiguration config, SuspicionService.SuspicionEntry entry) {
        int sum = 0;
        for (String reason : entry.reasons()) {
            sum += scoreForReason(config, reason);
        }
        return clamp(sum, maxScore(config));
    }

    public static RiskLevel riskLevel(FileConfiguration config, int score) {
        int lowMax = config.getInt("scoring.thresholds.low-max", 33);
        int moderateMax = config.getInt("scoring.thresholds.moderate-max", 66);
        if (score <= lowMax) {
            return RiskLevel.LOW;
        }
        if (score <= moderateMax) {
            return RiskLevel.MODERATE;
        }
        return RiskLevel.HIGH;
    }

    public static String riskColor(FileConfiguration config, RiskLevel level) {
        return config.getString("scoring.colors." + level.name().toLowerCase(Locale.ROOT),
                switch (level) {
                    case LOW -> "&#55FF55";
                    case MODERATE -> "&#FFAA00";
                    case HIGH -> "&#FF5555";
                });
    }

    public static String riskLabel(FileConfiguration config, RiskLevel level) {
        return config.getString("scoring.labels." + level.name().toLowerCase(Locale.ROOT),
                switch (level) {
                    case LOW -> "Low";
                    case MODERATE -> "Moderate";
                    case HIGH -> "High";
                });
    }

    public static String formatBesideName(FileConfiguration config, int score) {
        RiskLevel level = riskLevel(config, score);
        return riskColor(config, level) + "(" + riskLabel(config, level) + ")";
    }

    public static int maxScore(FileConfiguration config) {
        return Math.max(1, config.getInt("scoring.max-score", 100));
    }

    private static int clamp(int value, int max) {
        return Math.max(0, Math.min(max, value));
    }
}
