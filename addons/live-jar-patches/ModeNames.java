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
}
