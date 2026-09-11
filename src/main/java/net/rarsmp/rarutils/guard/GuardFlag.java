package net.rarsmp.rarutils.guard;

public enum GuardFlag {
    BREAK("break"),
    PLACE("place"),
    INTERACT("interact"),
    PVP("pvp"),
    PICKUP("pickup"),
    DROP("drop"),
    FALL_DAMAGE("fall-damage");

    private final String configKey;

    GuardFlag(String configKey) {
        this.configKey = configKey;
    }

    public String configKey() {
        return configKey;
    }

    public static GuardFlag fromConfigKey(String key) {
        if (key == null) {
            return null;
        }
        for (GuardFlag flag : values()) {
            if (flag.configKey.equalsIgnoreCase(key)) {
                return flag;
            }
        }
        return null;
    }
}
