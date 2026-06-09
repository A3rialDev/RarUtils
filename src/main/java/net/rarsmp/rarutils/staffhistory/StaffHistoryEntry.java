package net.rarsmp.rarutils.staffhistory;

import java.util.UUID;

public record StaffHistoryEntry(
        long id,
        UUID targetUuid,
        String targetName,
        UUID staffUuid,
        String staffName,
        String command,
        String detail,
        StaffHistoryType type,
        long timestamp,
        boolean positive
) {
}
