package net.rarsmp.rarutils.crate;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Locale;

/**
 * Per-crate key configuration: whether keys are virtual (a stored balance),
 * physical (a real item players carry), or both, plus how the physical item looks.
 */
public final class CrateKeySettings {

    /** Where a crate's keys live. */
    public enum Mode {
        /** Balance only — no item ever enters the inventory. */
        VIRTUAL,
        /** A real item players hold, trade and lose on death. */
        PHYSICAL,
        /** Both accepted; physical keys are consumed before the balance. */
        BOTH;

        public static Mode parse(String raw, Mode fallback) {
            if (raw == null || raw.isBlank()) {
                return fallback;
            }
            try {
                return valueOf(raw.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                return fallback;
            }
        }

        public boolean allowsVirtual() {
            return this != PHYSICAL;
        }

        public boolean allowsPhysical() {
            return this != VIRTUAL;
        }
    }

    private static final Material DEFAULT_MATERIAL = Material.CANDLE;

    private Mode mode = Mode.VIRTUAL;
    private Material material = DEFAULT_MATERIAL;
    private String nameColor = "#FFAA00";
    private String nameLabel = "Crate Key";
    /** Resource-pack item model id, e.g. {@code rarsmp:key_rare}. Blank = vanilla look. */
    private String itemModel = "";
    /** Where the crate physically is, shown on the key. */
    private String whereToUse = "/warp crates";
    /** Command that opens the crate menu, shown on the key. */
    private String command = "/crates";

    public static CrateKeySettings fromSection(ConfigurationSection section, ConfigurationSection defaults) {
        CrateKeySettings settings = new CrateKeySettings();
        settings.mode = Mode.parse(string(section, defaults, "mode", null), Mode.VIRTUAL);
        settings.material = parseMaterial(string(section, defaults, "material", null));
        settings.nameColor = normalizeHex(string(section, defaults, "name-color", "#FFAA00"));
        settings.nameLabel = string(section, defaults, "name", "Crate Key");
        settings.itemModel = string(section, defaults, "item-model", "");
        settings.whereToUse = string(section, defaults, "where", "/warp crates");
        settings.command = string(section, defaults, "command", "/crates");
        return settings;
    }

    public void write(ConfigurationSection section) {
        section.set("mode", mode.name());
        section.set("material", material.name());
        section.set("name-color", nameColor);
        section.set("name", nameLabel);
        section.set("item-model", itemModel);
        section.set("where", whereToUse);
        section.set("command", command);
    }

    public CrateKeySettings copy() {
        CrateKeySettings copy = new CrateKeySettings();
        copy.mode = mode;
        copy.material = material;
        copy.nameColor = nameColor;
        copy.nameLabel = nameLabel;
        copy.itemModel = itemModel;
        copy.whereToUse = whereToUse;
        copy.command = command;
        return copy;
    }

    /** Item name with hex colour and bold, e.g. {@code &#FFAA00&lRare Key}. */
    public String styledName() {
        return "&" + nameColor + "&l" + nameLabel;
    }

    public Mode getMode() {
        return mode;
    }

    public void setMode(Mode mode) {
        if (mode != null) {
            this.mode = mode;
        }
    }

    /** Advances VIRTUAL -> PHYSICAL -> BOTH -> VIRTUAL, for GUI cycling. */
    public Mode cycleMode() {
        mode = switch (mode) {
            case VIRTUAL -> Mode.PHYSICAL;
            case PHYSICAL -> Mode.BOTH;
            case BOTH -> Mode.VIRTUAL;
        };
        return mode;
    }

    public Material getMaterial() {
        return material;
    }

    public void setMaterial(Material material) {
        if (material != null && material.isItem() && !material.isAir()) {
            this.material = material;
        }
    }

    public String getNameColor() {
        return nameColor;
    }

    /** Ignores invalid input so a typo never silently wipes the configured colour. */
    public void setNameColor(String nameColor) {
        String parsed = parseHex(nameColor);
        if (parsed != null) {
            this.nameColor = parsed;
        }
    }

    public String getNameLabel() {
        return nameLabel;
    }

    public void setNameLabel(String nameLabel) {
        if (nameLabel != null && !nameLabel.isBlank()) {
            this.nameLabel = nameLabel;
        }
    }

    public String getItemModel() {
        return itemModel;
    }

    public void setItemModel(String itemModel) {
        this.itemModel = itemModel == null ? "" : itemModel.trim();
    }

    public String getWhereToUse() {
        return whereToUse;
    }

    public void setWhereToUse(String whereToUse) {
        if (whereToUse != null && !whereToUse.isBlank()) {
            this.whereToUse = whereToUse;
        }
    }

    public String getCommand() {
        return command;
    }

    public void setCommand(String command) {
        if (command != null && !command.isBlank()) {
            this.command = command;
        }
    }

    private static Material parseMaterial(String raw) {
        if (raw == null || raw.isBlank()) {
            return DEFAULT_MATERIAL;
        }
        Material parsed = Material.matchMaterial(raw.trim().toUpperCase(Locale.ROOT));
        if (parsed == null || !parsed.isItem() || parsed.isAir()) {
            return DEFAULT_MATERIAL;
        }
        return parsed;
    }

    /** Accepts {@code FFAA00}, {@code #FFAA00} or {@code &#FFAA00}; falls back to the default. */
    private static String normalizeHex(String input) {
        String parsed = parseHex(input);
        return parsed == null ? "#FFAA00" : parsed;
    }

    /** @return {@code #RRGGBB}, or null when the input is not a hex colour. */
    private static String parseHex(String input) {
        if (input == null || input.isBlank()) {
            return null;
        }
        String hex = input.replace("&#", "").replace("#", "").trim();
        if (hex.length() != 6 || !hex.chars().allMatch(c -> Character.digit(c, 16) >= 0)) {
            return null;
        }
        return "#" + hex.toUpperCase(Locale.ROOT);
    }

    private static String string(ConfigurationSection section, ConfigurationSection defaults,
                                 String key, String fallback) {
        if (section != null && section.contains(key)) {
            return section.getString(key, fallback);
        }
        if (defaults != null && defaults.contains(key)) {
            return defaults.getString(key, fallback);
        }
        return fallback;
    }
}
