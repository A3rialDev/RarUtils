package net.rarsmp.rarutils.duel;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.UUID;

public final class DuelStatsService {

    private final RarUtils plugin;
    private FileConfiguration data;

    public DuelStatsService(RarUtils plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        File file = new File(plugin.getDataFolder(), "data/duel-stats.yml");
        if (!file.exists()) {
            data = new YamlConfiguration();
            return;
        }
        data = YamlConfiguration.loadConfiguration(file);
    }

    public int wins(UUID uuid) {
        return data.getInt(path(uuid) + ".wins", 0);
    }

    public int losses(UUID uuid) {
        return data.getInt(path(uuid) + ".losses", 0);
    }

    public int winPercent(UUID uuid) {
        // Earned odds: start at 0%, each win adds a step, each loss removes
        // one. Never below 0 or above 100 — no free 50% for unplayed players.
        int step = Math.max(1, plugin.getDuelConfig().getInt("settings.odds-step-percent", 5));
        int score = (wins(uuid) - losses(uuid)) * step;
        return Math.max(0, Math.min(100, score));
    }

    public void recordWin(UUID uuid) {
        data.set(path(uuid) + ".wins", wins(uuid) + 1);
        save();
    }

    public void recordLoss(UUID uuid) {
        data.set(path(uuid) + ".losses", losses(uuid) + 1);
        save();
    }

    private static String path(UUID uuid) {
        return uuid.toString();
    }

    private void save() {
        File file = new File(plugin.getDataFolder(), "data/duel-stats.yml");
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        try {
            data.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Failed to save duel stats: " + ex.getMessage());
        }
    }
}
