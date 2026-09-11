package net.rarsmp.rarutils.portal;

import org.bukkit.configuration.ConfigurationSection;

public final class PortalZoneSettings {

    private String command;
    private boolean countdownEnabled;
    private int countdownSeconds;

    public PortalZoneSettings(String command, boolean countdownEnabled, int countdownSeconds) {
        this.command = command == null ? "" : command;
        this.countdownEnabled = countdownEnabled;
        this.countdownSeconds = countdownSeconds;
    }

    public static PortalZoneSettings defaults() {
        return new PortalZoneSettings("", true, 5);
    }

    public static PortalZoneSettings fromSection(ConfigurationSection section) {
        if (section == null) {
            return defaults();
        }
        return new PortalZoneSettings(
                section.getString("command", ""),
                section.getBoolean("countdown-enabled", true),
                section.getInt("countdown-seconds", 5));
    }

    public String command() {
        return command;
    }

    public void setCommand(String command) {
        this.command = command == null ? "" : command.trim();
    }

    public boolean countdownEnabled() {
        return countdownEnabled;
    }

    public void setCountdownEnabled(boolean countdownEnabled) {
        this.countdownEnabled = countdownEnabled;
    }

    public boolean toggleCountdown() {
        countdownEnabled = !countdownEnabled;
        return countdownEnabled;
    }

    public int countdownSeconds() {
        return countdownSeconds;
    }

    public void write(ConfigurationSection section) {
        section.set("command", command);
        section.set("countdown-enabled", countdownEnabled);
        section.set("countdown-seconds", countdownSeconds);
    }
}
