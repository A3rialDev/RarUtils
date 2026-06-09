package net.rarsmp.rarutils.punish;

public class PunishPreset {

    private final String    name;
    private final PunishType type;
    private final String    defaultDuration;

    public PunishPreset(String name, PunishType type, String defaultDuration) {
        this.name            = name;
        this.type            = type;
        this.defaultDuration = defaultDuration;
    }

    public String    getName()            { return name;            }
    public PunishType getType()           { return type;            }
    public String    getDefaultDuration() { return defaultDuration; }

    public long defaultExpiresAt() {
        if (type == PunishType.WARN || type == PunishType.KICK) return -1;
        return Punishment.parseDuration(defaultDuration);
    }

    public long resolveExpiresAt(String overrideDuration) {
        if (overrideDuration == null || overrideDuration.isBlank()) return defaultExpiresAt();
        if (type == PunishType.WARN || type == PunishType.KICK)     return -1;
        return Punishment.parseDuration(overrideDuration);
    }
}
