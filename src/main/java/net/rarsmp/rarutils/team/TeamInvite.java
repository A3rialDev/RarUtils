package net.rarsmp.rarutils.team;

import java.util.UUID;

public record TeamInvite(
        String teamId,
        UUID targetUuid,
        UUID inviterUuid,
        long createdAt
) {
}
