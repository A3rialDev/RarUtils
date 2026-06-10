package net.rarsmp.rarutils.stats;

import java.util.Comparator;

public enum LeaderboardType {
    PLAYER_KILLS("player-kills", "&#FF5555&lPlayer Kills", Comparator.comparingInt(PlayerStats::playerKills).reversed()),
    MOB_KILLS("mob-kills", "&#55FF55&lMob Kills", Comparator.comparingInt(PlayerStats::mobKills).reversed()),
    DEATHS("deaths", "&#AAAAAA&lDeaths", Comparator.comparingInt(PlayerStats::deaths).reversed()),
    PLAYTIME("playtime", "&#55AAFF&lPlaytime", Comparator.comparingLong(PlayerStats::playtimeSeconds).reversed()),
    BLOCKS("blocks-broken", "&#FF8900&lBlocks Broken", Comparator.comparingLong(PlayerStats::blocksBroken).reversed());

    private final String key;
    private final String title;
    private final Comparator<PlayerStats> comparator;

    LeaderboardType(String key, String title, Comparator<PlayerStats> comparator) {
        this.key = key;
        this.title = title;
        this.comparator = comparator;
    }

    public String key() {
        return key;
    }

    public String title() {
        return title;
    }

    public Comparator<PlayerStats> comparator() {
        return comparator;
    }

    public long value(PlayerStats stats) {
        return switch (this) {
            case PLAYER_KILLS -> stats.playerKills();
            case MOB_KILLS -> stats.mobKills();
            case DEATHS -> stats.deaths();
            case PLAYTIME -> stats.playtimeSeconds();
            case BLOCKS -> stats.blocksBroken();
        };
    }

    public LeaderboardType next() {
        LeaderboardType[] values = values();
        return values[(ordinal() + 1) % values.length];
    }

    public String loreLabel() {
        return switch (this) {
            case PLAYER_KILLS -> "Player Kills";
            case MOB_KILLS -> "Mob Kills";
            case DEATHS -> "Deaths";
            case PLAYTIME -> "Playtime";
            case BLOCKS -> "Blocks Broken";
        };
    }
}
