package net.rarsmp.rarutils.stats;

import org.bukkit.Material;

public enum LeaderboardType {
    PLAYTIME("playtime", "Playtime", "&#FFFF00&lPlaytime Leaderboard", "&#FFFF00", Material.CLOCK, 10),
    PLAYER_KILLS("player-kills", "Kills", "&#FF0000&lKills Leaderboard", "&#FF0000", Material.DIAMOND_SWORD, 11),
    DEATHS("deaths", "Deaths", "&#FFA500&lDeaths Leaderboard", "&#FFA500", Material.SKELETON_SKULL, 12),
    BALANCE("balance", "Balance", "&#55FF55&lBalance Leaderboard", "&#55FF55", Material.EMERALD, 13),
    SHARDS("shards", "Gems", "&#b347ff&lGems Leaderboard", "&#b347ff", Material.AMETHYST_SHARD, 14),
    MOB_KILLS("mob-kills", "Mob Kills", "&#55AAFF&lMob Kills Leaderboard", "&#55AAFF", Material.ZOMBIE_HEAD, 15),
    KDR("kdr", "K/D Ratio", "&#FF5555&lK/D Ratio Leaderboard", "&#FF5555", Material.NETHERITE_SWORD, 16),
    MAX_KILLSTREAK("max-killstreak", "Killstreak", "&#E11B34&lKillstreak Leaderboard", "&#E11B34", Material.DIAMOND_SWORD, 22);

    private final String key;
    private final String loreLabel;
    private final String title;
    private final String accentColor;
    private final Material icon;
    private final int menuSlot;

    LeaderboardType(String key, String loreLabel, String title, String accentColor, Material icon, int menuSlot) {
        this.key = key;
        this.loreLabel = loreLabel;
        this.title = title;
        this.accentColor = accentColor;
        this.icon = icon;
        this.menuSlot = menuSlot;
    }

    public String key() {
        return key;
    }

    public String loreLabel() {
        return loreLabel;
    }

    public String title() {
        return title;
    }

    public String accentColor() {
        return accentColor;
    }

    public Material icon() {
        return icon;
    }

    public int menuSlot() {
        return menuSlot;
    }

    public static LeaderboardType fromKey(String key) {
        if (key == null) {
            return null;
        }
        String normalized = key.toLowerCase().replace('_', '-');
        for (LeaderboardType type : values()) {
            if (type.key.equalsIgnoreCase(normalized)) {
                return type;
            }
        }
        return null;
    }
}
