package net.rarsmp.rarutils.crate.effects;

import org.bukkit.Color;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Locale;

public final class CrateEffectsSettings {

    /** Master switch — off makes the crate "basic": no animation, no aura, instant reward. */
    private boolean effectsEnabled = true;
    private boolean animationEnabled = true;
    private int animationDurationTicks = 40;
    private double animationFloatHeight = 1.4;
    private boolean auraEnabled = true;
    private String auraParticle = "DUST";
    private String auraColor = "FF9500";
    private int auraAmount = 6;
    private double auraSpread = 0.35;
    private double auraHeight = 0.9;

    public static CrateEffectsSettings fromSection(ConfigurationSection section, ConfigurationSection defaults) {
        CrateEffectsSettings settings = new CrateEffectsSettings();
        settings.effectsEnabled = bool(section, defaults, "effects-enabled", true);
        settings.animationEnabled = bool(section, defaults, "animation-enabled", true);
        settings.animationDurationTicks = Math.max(10, integer(section, defaults, "animation-duration-ticks", 40));
        settings.animationFloatHeight = Math.max(0.5, number(section, defaults, "animation-float-height", 1.4));
        settings.auraEnabled = bool(section, defaults, "aura-enabled", true);
        settings.auraParticle = string(section, defaults, "aura-particle", "DUST");
        settings.auraColor = normalizeHex(string(section, defaults, "aura-color", "FF9500"));
        settings.auraAmount = Math.max(1, Math.min(20, integer(section, defaults, "aura-amount", 6)));
        settings.auraSpread = Math.max(0.05, number(section, defaults, "aura-spread", 0.35));
        settings.auraHeight = Math.max(0.1, number(section, defaults, "aura-height", 0.9));
        return settings;
    }

    public void write(ConfigurationSection section) {
        section.set("effects-enabled", effectsEnabled);
        section.set("animation-enabled", animationEnabled);
        section.set("animation-duration-ticks", animationDurationTicks);
        section.set("animation-float-height", animationFloatHeight);
        section.set("aura-enabled", auraEnabled);
        section.set("aura-particle", auraParticle);
        section.set("aura-color", auraColor);
        section.set("aura-amount", auraAmount);
        section.set("aura-spread", auraSpread);
        section.set("aura-height", auraHeight);
    }

    public CrateEffectsSettings copy() {
        CrateEffectsSettings copy = new CrateEffectsSettings();
        copy.effectsEnabled = effectsEnabled;
        copy.animationEnabled = animationEnabled;
        copy.animationDurationTicks = animationDurationTicks;
        copy.animationFloatHeight = animationFloatHeight;
        copy.auraEnabled = auraEnabled;
        copy.auraParticle = auraParticle;
        copy.auraColor = auraColor;
        copy.auraAmount = auraAmount;
        copy.auraSpread = auraSpread;
        copy.auraHeight = auraHeight;
        return copy;
    }

    public boolean isEffectsEnabled() {
        return effectsEnabled;
    }

    public void setEffectsEnabled(boolean effectsEnabled) {
        this.effectsEnabled = effectsEnabled;
    }

    /** Raw stored flag, ignoring the master switch — for toggling in the settings GUI. */
    public boolean isAnimationFlag() {
        return animationEnabled;
    }

    /** Raw stored flag, ignoring the master switch — for toggling in the settings GUI. */
    public boolean isAuraFlag() {
        return auraEnabled;
    }

    public boolean isAnimationEnabled() {
        return effectsEnabled && animationEnabled;
    }

    public void setAnimationEnabled(boolean animationEnabled) {
        this.animationEnabled = animationEnabled;
    }

    public int getAnimationDurationTicks() {
        return animationDurationTicks;
    }

    public void setAnimationDurationTicks(int animationDurationTicks) {
        this.animationDurationTicks = Math.max(10, animationDurationTicks);
    }

    public double getAnimationFloatHeight() {
        return animationFloatHeight;
    }

    public void setAnimationFloatHeight(double animationFloatHeight) {
        this.animationFloatHeight = Math.max(0.5, animationFloatHeight);
    }

    public boolean isAuraEnabled() {
        return effectsEnabled && auraEnabled;
    }

    public void setAuraEnabled(boolean auraEnabled) {
        this.auraEnabled = auraEnabled;
    }

    public String getAuraParticle() {
        return auraParticle;
    }

    public void setAuraParticle(String auraParticle) {
        if (auraParticle != null && !auraParticle.isBlank()) {
            this.auraParticle = auraParticle.toUpperCase(Locale.ROOT);
        }
    }

    public String getAuraColor() {
        return auraColor;
    }

    public void setAuraColor(String auraColor) {
        this.auraColor = normalizeHex(auraColor);
    }

    public int getAuraAmount() {
        return auraAmount;
    }

    public void setAuraAmount(int auraAmount) {
        this.auraAmount = Math.max(1, Math.min(20, auraAmount));
    }

    public double getAuraSpread() {
        return auraSpread;
    }

    public double getAuraHeight() {
        return auraHeight;
    }

    public Color toBukkitColor() {
        try {
            return Color.fromRGB(Integer.parseInt(auraColor, 16));
        } catch (NumberFormatException ex) {
            return Color.fromRGB(0xFF9500);
        }
    }

    private static boolean bool(ConfigurationSection section, ConfigurationSection defaults, String key, boolean fallback) {
        if (section != null && section.contains(key)) {
            return section.getBoolean(key);
        }
        if (defaults != null && defaults.contains(key)) {
            return defaults.getBoolean(key);
        }
        return fallback;
    }

    private static int integer(ConfigurationSection section, ConfigurationSection defaults, String key, int fallback) {
        if (section != null && section.contains(key)) {
            return section.getInt(key);
        }
        if (defaults != null && defaults.contains(key)) {
            return defaults.getInt(key);
        }
        return fallback;
    }

    private static double number(ConfigurationSection section, ConfigurationSection defaults, String key, double fallback) {
        if (section != null && section.contains(key)) {
            return section.getDouble(key);
        }
        if (defaults != null && defaults.contains(key)) {
            return defaults.getDouble(key);
        }
        return fallback;
    }

    private static String string(ConfigurationSection section, ConfigurationSection defaults, String key, String fallback) {
        if (section != null && section.contains(key)) {
            return section.getString(key, fallback);
        }
        if (defaults != null && defaults.contains(key)) {
            return defaults.getString(key, fallback);
        }
        return fallback;
    }

    private static String normalizeHex(String input) {
        if (input == null || input.isBlank()) {
            return "FF9500";
        }
        String hex = input.replace("#", "").replace("&#", "").trim();
        if (hex.length() == 6) {
            return hex.toUpperCase(Locale.ROOT);
        }
        return "FF9500";
    }
}
