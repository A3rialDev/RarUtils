package net.rarsmp.rarutils.voicechat;

import java.util.Arrays;
import java.util.UUID;

final class VoiceChatAudioBuffer {

    private short[] pcm = new short[0];
    private long firstPacketAtMs;
    private long lastFlushAttemptMs;

    synchronized void append(short[] decoded) {
        if (decoded == null || decoded.length == 0) {
            return;
        }
        if (pcm.length == 0) {
            firstPacketAtMs = System.currentTimeMillis();
        }
        short[] merged = Arrays.copyOf(pcm, pcm.length + decoded.length);
        System.arraycopy(decoded, 0, merged, pcm.length, decoded.length);
        pcm = merged;
    }

    synchronized short[] drainIfReady(int minDurationMs, int bufferMs, long nowMs) {
        if (pcm.length == 0) {
            return null;
        }
        int durationMs = WavUtil.durationMs(pcm);
        long ageMs = nowMs - firstPacketAtMs;
        if (durationMs < minDurationMs && ageMs < bufferMs) {
            return null;
        }
        if (nowMs - lastFlushAttemptMs < bufferMs && durationMs < bufferMs) {
            return null;
        }
        lastFlushAttemptMs = nowMs;
        short[] snapshot = pcm;
        pcm = new short[0];
        firstPacketAtMs = 0L;
        return snapshot;
    }

    synchronized void clear() {
        pcm = new short[0];
        firstPacketAtMs = 0L;
    }

    synchronized boolean isEmpty() {
        return pcm.length == 0;
    }
}
