package net.rarsmp.rarutils.guard;

import org.bukkit.configuration.ConfigurationSection;

public final class GuardRegionSettings {

    private boolean allowBreak;
    private boolean allowPlace;
    private boolean allowInteract;
    private boolean allowPvp;
    private boolean allowPickup;
    private boolean allowDrop;
    private boolean allowFallDamage;
    private boolean doubleJump;
    private boolean spawnEffect;
    private boolean zoneNotify;
    private boolean allowMobSpawn;
    private boolean allowHungerLoss;
    private boolean islandFallProtection;

    public GuardRegionSettings(
            boolean allowBreak,
            boolean allowPlace,
            boolean allowInteract,
            boolean allowPvp,
            boolean allowPickup,
            boolean allowDrop,
            boolean allowFallDamage,
            boolean doubleJump,
            boolean spawnEffect,
            boolean zoneNotify,
            boolean allowMobSpawn,
            boolean allowHungerLoss,
            boolean islandFallProtection
    ) {
        this.allowBreak = allowBreak;
        this.allowPlace = allowPlace;
        this.allowInteract = allowInteract;
        this.allowPvp = allowPvp;
        this.allowPickup = allowPickup;
        this.allowDrop = allowDrop;
        this.allowFallDamage = allowFallDamage;
        this.doubleJump = doubleJump;
        this.spawnEffect = spawnEffect;
        this.zoneNotify = zoneNotify;
        this.allowMobSpawn = allowMobSpawn;
        this.allowHungerLoss = allowHungerLoss;
        this.islandFallProtection = islandFallProtection;
    }

    public static GuardRegionSettings defaults(GuardZoneType type) {
        return switch (type) {
            case RTP -> new GuardRegionSettings(
                    false, false, false, true, false, false, true,
                    false, false, false, false, true, false);
            case AFK -> new GuardRegionSettings(
                    false, false, false, false, false, false, false,
                    false, false, false, false, true, false);
            case GUARD -> new GuardRegionSettings(
                    false, false, false, false, false, false, false,
                    true, true, true, false, false, false);
            case CUSTOM -> new GuardRegionSettings(
                    false, false, false, false, false, false, false,
                    false, false, false, false, true, false);
        };
    }

    public static GuardRegionSettings fromSection(ConfigurationSection section, GuardZoneType type) {
        GuardRegionSettings defaults = defaults(type);
        if (section == null) {
            return defaults;
        }
        ConfigurationSection settings = section.getConfigurationSection("settings");
        if (settings == null) {
            return defaults;
        }
        return new GuardRegionSettings(
                settings.getBoolean("allow-break", defaults.allowBreak),
                settings.getBoolean("allow-place", defaults.allowPlace),
                settings.getBoolean("allow-interact", defaults.allowInteract),
                settings.getBoolean("allow-pvp", defaults.allowPvp),
                settings.getBoolean("allow-pickup", defaults.allowPickup),
                settings.getBoolean("allow-drop", defaults.allowDrop),
                settings.getBoolean("allow-fall-damage", defaults.allowFallDamage),
                settings.getBoolean("double-jump", defaults.doubleJump),
                settings.getBoolean("spawn-effect", defaults.spawnEffect),
                settings.getBoolean("zone-notify", defaults.zoneNotify),
                settings.getBoolean("allow-mob-spawn", defaults.allowMobSpawn),
                settings.getBoolean("allow-hunger-loss", defaults.allowHungerLoss),
                settings.getBoolean("island-fall-protection", defaults.islandFallProtection));
    }

    public boolean allowBreak() {
        return allowBreak;
    }

    public boolean allowPlace() {
        return allowPlace;
    }

    public boolean allowInteract() {
        return allowInteract;
    }

    public boolean allowPvp() {
        return allowPvp;
    }

    public boolean allowPickup() {
        return allowPickup;
    }

    public boolean allowDrop() {
        return allowDrop;
    }

    public boolean allowFallDamage() {
        return allowFallDamage;
    }

    public boolean doubleJump() {
        return doubleJump;
    }

    public boolean spawnEffect() {
        return spawnEffect;
    }

    public boolean zoneNotify() {
        return zoneNotify;
    }

    public boolean allowMobSpawn() {
        return allowMobSpawn;
    }

    public boolean allowHungerLoss() {
        return allowHungerLoss;
    }

    public boolean islandFallProtection() {
        return islandFallProtection;
    }

    public boolean isAllowed(GuardFlag flag) {
        return switch (flag) {
            case BREAK -> allowBreak;
            case PLACE -> allowPlace;
            case INTERACT -> allowInteract;
            case PVP -> allowPvp;
            case PICKUP -> allowPickup;
            case DROP -> allowDrop;
            case FALL_DAMAGE -> allowFallDamage;
        };
    }

    public boolean toggle(GuardFlag flag) {
        return switch (flag) {
            case BREAK -> allowBreak = !allowBreak;
            case PLACE -> allowPlace = !allowPlace;
            case INTERACT -> allowInteract = !allowInteract;
            case PVP -> allowPvp = !allowPvp;
            case PICKUP -> allowPickup = !allowPickup;
            case DROP -> allowDrop = !allowDrop;
            case FALL_DAMAGE -> allowFallDamage = !allowFallDamage;
        };
    }

    public boolean toggleDoubleJump() {
        doubleJump = !doubleJump;
        return doubleJump;
    }

    public boolean toggleSpawnEffect() {
        spawnEffect = !spawnEffect;
        return spawnEffect;
    }

    public boolean toggleZoneNotify() {
        zoneNotify = !zoneNotify;
        return zoneNotify;
    }

    public boolean toggleMobSpawn() {
        allowMobSpawn = !allowMobSpawn;
        return allowMobSpawn;
    }

    public boolean toggleAllowHungerLoss() {
        allowHungerLoss = !allowHungerLoss;
        return allowHungerLoss;
    }

    public boolean toggleIslandFallProtection() {
        islandFallProtection = !islandFallProtection;
        return islandFallProtection;
    }

    public void setZoneNotify(boolean zoneNotify) {
        this.zoneNotify = zoneNotify;
    }

    public void write(ConfigurationSection regionSection) {
        ConfigurationSection settings = regionSection.getConfigurationSection("settings");
        if (settings == null) {
            settings = regionSection.createSection("settings");
        }
        settings.set("allow-break", allowBreak);
        settings.set("allow-place", allowPlace);
        settings.set("allow-interact", allowInteract);
        settings.set("allow-pvp", allowPvp);
        settings.set("allow-pickup", allowPickup);
        settings.set("allow-drop", allowDrop);
        settings.set("allow-fall-damage", allowFallDamage);
        settings.set("double-jump", doubleJump);
        settings.set("spawn-effect", spawnEffect);
        settings.set("zone-notify", zoneNotify);
        settings.set("allow-mob-spawn", allowMobSpawn);
        settings.set("allow-hunger-loss", allowHungerLoss);
        settings.set("island-fall-protection", islandFallProtection);
    }
}
