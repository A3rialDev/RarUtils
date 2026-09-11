package net.rarsmp.rarutils.guard;

import java.util.Locale;

final class GuardNotifyUtil {

    private GuardNotifyUtil() {
    }

    static Boolean parseToggle(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return switch (raw.toLowerCase(Locale.ROOT)) {
            case "on", "true", "yes", "enable", "enabled", "notify-on", "notifyon" -> true;
            case "off", "false", "no", "disable", "disabled", "notify-off", "notifyoff" -> false;
            default -> null;
        };
    }
}
