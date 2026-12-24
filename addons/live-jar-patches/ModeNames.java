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
}
