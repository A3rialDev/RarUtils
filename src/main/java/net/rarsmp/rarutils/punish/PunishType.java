package net.rarsmp.rarutils.punish;

import org.bukkit.Material;

public enum PunishType {
    BAN       ("Ban",       "§c", "", Material.RED_CONCRETE,    "banned",      true),
    MUTE      ("Mute",      "§6", "", Material.ORANGE_CONCRETE, "muted",       true),
    WARN      ("Warning",   "§e", "", Material.YELLOW_CONCRETE, "warned",      true),
    KICK      ("Kick",      "§d", "", Material.PURPLE_CONCRETE, "kicked",      true),
    BLACKLIST ("Blacklist", "§4", "", Material.BLACK_CONCRETE,  "blacklisted", false);

    private final String   display;
    private final String   color;
    private final String   icon;
    private final Material badge;
    private final String   verb;
    private final boolean  appealable;

    PunishType(String display, String color, String icon, Material badge, String verb, boolean appealable) {
        this.display    = display;
        this.color      = color;
        this.icon       = icon;
        this.badge      = badge;
        this.verb       = verb;
        this.appealable = appealable;
    }

    public String   getDisplay()    { return display;    }
    public String   getColor()      { return color;      }
    public String   getIcon()       { return icon;       }
    public Material getBadge()      { return badge;      }

    public String   getVerb()       { return verb;       }

    public boolean  isAppealable()  { return appealable; }

    public String label() { return color + display; }

    public static PunishType fromString(String s) {
        if (s == null) return null;
        try { return valueOf(s.toUpperCase()); } catch (IllegalArgumentException e) { return null; }
    }

    public static PunishType[] guiFilterOptions() {
        return new PunishType[]{BAN, MUTE, WARN, KICK};
    }
}
