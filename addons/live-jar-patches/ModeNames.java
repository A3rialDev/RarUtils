package net.rarsmp.rarevents;

/** Display names for the gamemodes; the kit ids (and commands) stay as they are. */
final class ModeNames {
    static String of(String id) {
        if (id == null) return null;
        return switch (id.toLowerCase(java.util.Locale.ROOT)) {
            case "onlysword" -> "Sword Royale";
            case "mace" -> "MACEPVP";
            case "axe" -> "AxePVP";
            case "uhc" -> "UHCPVP";
            default -> null;
        };
    }

    /** 2s, 3m, 3m 20s, 1h 5m */
    static String shortTime(long seconds) {
        long left = Math.max(0, seconds), h = left / 3600, min = left % 3600 / 60, s = left % 60;
        if (h > 0) return min > 0 ? h + "h " + min + "m" : h + "h";
        if (min > 0) return s > 0 ? min + "m " + s + "s" : min + "m";
        return s + "s";
    }

    static String ready(String map, String kit, String time) {
        String name = of(kit);
        return "&#9BFF00Event ready: &f" + map + " &7(kit: " + (name != null ? name : kit) + ") &#9BFF00starts in &f" + time
                + "&#9BFF00. The whitelist is off.";
    }

    static final String BLUE = "&#33A7FF";

    private static String label(String kit) {
        if (kit == null || kit.isEmpty()) return "Event";
        String name = of(kit);
        return name != null ? name : kit;
    }

    /** The big 5..1 on screen. */
    static String number(String color, long seconds) {
        return color + seconds;
    }

    static String startsIn(long seconds, String word, String kit) {
        return "&f" + label(kit) + " starts in " + seconds + word;
    }

    static String startingIn(String kit) {
        return BLUE + label(kit) + " &fstarts in ";
    }

    static String bar(String time, String rest, String kit) {
        if (time.matches("[1-5]s")) return ""; // the big title is counting down
        return "&#FF9500&lEVENTS &#888888\u25b7 " + BLUE + label(kit) + " &fstarts in " + BLUE + time + rest;
    }

    static String count(String label, String color, int left) {
        return label + " &8\u27a0 &fin " + color + left + "s";
    }
}
