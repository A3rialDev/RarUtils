package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;

public final class PeakPlayerService {

    private final RarUtils plugin;
    private int peakOnline;

    public PeakPlayerService(RarUtils plugin) {
        this.plugin = plugin;
        load();
        peakOnline = Math.max(peakOnline, Bukkit.getOnlinePlayers().size());
    }

    private void load() {
        YamlConfiguration yaml = plugin.getYamlBlobStore().loadYaml("server-stats", "data/server-stats.yml");
        peakOnline = yaml.getInt("peak-online", 0);
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("peak-online", peakOnline);
        plugin.getYamlBlobStore().saveYamlSync("server-stats", yaml);
    }

    public void recordOnlineCount() {
        int online = Bukkit.getOnlinePlayers().size();
        if (online > peakOnline) {
            peakOnline = online;
            plugin.getAsyncExecutor().debouncedSave("server-stats", this::save);
        }
    }

    public int peakOnline() {
        return peakOnline;
    }
}
