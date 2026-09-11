package net.rarsmp.rarutils.rtpqueue;

import net.rarsmp.rarutils.rtp.RtpTargetWorld;

public record RtpQueueTarget(RtpTargetWorld world, String regionKey) {

    public String queueKey() {
        if (regionKey == null || regionKey.isBlank()) {
            return world.name();
        }
        return world.name() + ":" + regionKey;
    }

    public String displayName() {
        if (regionKey == null || regionKey.isBlank()) {
            return world.prettyName();
        }
        return world.prettyName() + " (" + regionKey + ")";
    }
}
