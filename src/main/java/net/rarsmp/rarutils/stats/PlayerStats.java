package net.rarsmp.rarutils.stats;

import java.util.UUID;

public final class PlayerStats {

    private final UUID uuid;
    private String name;
    private int playerKills;
    private int mobKills;
    private int deaths;
    private long playtimeSeconds;
    private long blocksBroken;
    private long fishCaught;

    public PlayerStats(UUID uuid, String name) {
        this.uuid = uuid;
        this.name = name;
    }

    static PlayerStats fromStored(UUID uuid, String name, int playerKills, int mobKills, int deaths,
                                  long playtimeSeconds, long blocksBroken, long fishCaught) {
        PlayerStats stats = new PlayerStats(uuid, name);
        stats.playerKills = playerKills;
        stats.mobKills = mobKills;
        stats.deaths = deaths;
        stats.playtimeSeconds = playtimeSeconds;
        stats.blocksBroken = blocksBroken;
        stats.fishCaught = fishCaught;
        return stats;
    }

    public UUID uuid() {
        return uuid;
    }

    public String name() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int playerKills() {
        return playerKills;
    }

    public void addPlayerKill() {
        playerKills++;
    }

    public int mobKills() {
        return mobKills;
    }

    public void addMobKill() {
        mobKills++;
    }

    public int deaths() {
        return deaths;
    }

    public void addDeath() {
        deaths++;
    }

    public long playtimeSeconds() {
        return playtimeSeconds;
    }

    public void addPlaytimeSeconds(long seconds) {
        playtimeSeconds += seconds;
    }

    public long blocksBroken() {
        return blocksBroken;
    }

    public void addBlocksBroken() {
        blocksBroken++;
    }

    public long fishCaught() {
        return fishCaught;
    }

    public void addFishCaught() {
        fishCaught++;
    }

    public double killDeathRatio() {
        if (deaths == 0) {
            return playerKills;
        }
        return (double) playerKills / deaths;
    }
}
