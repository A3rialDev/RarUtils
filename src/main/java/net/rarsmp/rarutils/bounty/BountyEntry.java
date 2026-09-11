package net.rarsmp.rarutils.bounty;

import java.util.UUID;

public record BountyEntry(UUID targetUuid, String targetName, double amount, long updatedAtMillis) {
}
