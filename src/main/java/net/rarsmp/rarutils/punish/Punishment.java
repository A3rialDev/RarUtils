package net.rarsmp.rarutils.punish;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Punishment {

    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter
            .ofPattern("MM/dd/yyyy hh:mma", Locale.US)
            .withZone(ZoneId.systemDefault());

    private final String      id;
    private final UUID        playerUuid;
    private final String      playerName;
    private final PunishType  type;
    private final String      reason;
    private final UUID        staffUuid;
    private final String      staffName;
    private final long        issuedAt;
    private       long        expiresAt;
    private       boolean     active;
    private final List<String> notes;

    public Punishment(String id, UUID playerUuid, String playerName, PunishType type,
                      String reason, UUID staffUuid, String staffName, long expiresAt) {
        this(id, playerUuid, playerName, type, reason, staffUuid, staffName,
             System.currentTimeMillis(), expiresAt, true, null);
    }

    public Punishment(String id, UUID playerUuid, String playerName, PunishType type,
                      String reason, UUID staffUuid, String staffName,
                      long issuedAt, long expiresAt, boolean active, List<String> notes) {
        this.id         = id;
        this.playerUuid = playerUuid;
        this.playerName = playerName;
        this.type       = type;
        this.reason     = reason;
        this.staffUuid  = staffUuid;
        this.staffName  = staffName;
        this.issuedAt   = issuedAt;
        this.expiresAt  = expiresAt;
        this.active     = active;
        this.notes      = notes != null ? new ArrayList<>(notes) : new ArrayList<>();
    }

    public String      getId()         { return id;         }
    public UUID        getPlayerUuid() { return playerUuid; }
    public String      getPlayerName() { return playerName; }
    public PunishType  getType()       { return type;       }
    public String      getReason()     { return reason;     }
    public UUID        getStaffUuid()  { return staffUuid;  }
    public String      getStaffName()  { return staffName;  }
    public long        getIssuedAt()   { return issuedAt;   }
    public long        getExpiresAt()  { return expiresAt;  }
    public boolean     isActive()      { return active;     }
    public List<String> getNotes()     { return notes;      }
    public boolean     isPermanent()   { return expiresAt == -1; }

    public void setActive(boolean active)       { this.active    = active;    }
    public void setExpiresAt(long expiresAt)    { this.expiresAt = expiresAt; }
    public void addNote(String note)            { notes.add(note); }

    public void extend(long extraMs) {
        if (isPermanent()) return;
        long base = Math.max(expiresAt, System.currentTimeMillis());
        this.expiresAt = base + extraMs;
    }

    public void makePermanent() { this.expiresAt = -1; }

    public boolean isExpired() {
        if (!active) return true;
        if (isPermanent()) return false;
        return System.currentTimeMillis() >= expiresAt;
    }

    public long getRemainingMs() {
        if (!active || isPermanent()) return -1;
        return Math.max(0, expiresAt - System.currentTimeMillis());
    }

    public String getFormattedRemaining() {
        if (!active || isExpired()) return "§8Expired";
        if (isPermanent()) return "§cPermanent";
        return "§f" + formatDuration(getRemainingMs());
    }

    public String getFormattedIssuedAt() {
        return formatShortDate(issuedAt);
    }

    public String getFormattedExpiresAt() {
        if (isPermanent()) {
            return "Permanent";
        }
        return formatShortDate(expiresAt);
    }

    public static String formatShortDate(long epochMs) {
        return SHORT_DATE.format(Instant.ofEpochMilli(epochMs)).toLowerCase(Locale.ROOT);
    }

    public static String formatDuration(long ms) {
        long s = ms / 1000;
        if (s < 60)   return s + "s";
        long m = s / 60; s %= 60;
        if (m < 60)   return m + "m " + (s > 0 ? s + "s" : "");
        long h = m / 60; m %= 60;
        if (h < 24)   return h + "h " + (m > 0 ? m + "m" : "");
        long d = h / 24; h %= 24;
        if (d < 7)    return d + "d " + (h > 0 ? h + "h" : "");
        long w = d / 7; d %= 7;
        return w + "w " + (d > 0 ? d + "d" : "");
    }

    public static long parseDuration(String input) {
        if (input == null) return -1;
        String lower = input.toLowerCase().trim();
        if (lower.equals("perm") || lower.equals("permanent") || lower.equals("-1")) return -1;
        long ms = 0;
        Matcher mat = Pattern.compile("(\\d+)([smhdwy])").matcher(lower);
        while (mat.find()) {
            long val = Long.parseLong(mat.group(1));
            ms += switch (mat.group(2)) {
                case "s" -> val * 1_000L;
                case "m" -> val * 60_000L;
                case "h" -> val * 3_600_000L;
                case "d" -> val * 86_400_000L;
                case "w" -> val * 604_800_000L;
                case "y" -> val * 31_536_000_000L;
                default  -> 0L;
            };
        }
        return ms > 0 ? System.currentTimeMillis() + ms : -1;
    }
}
