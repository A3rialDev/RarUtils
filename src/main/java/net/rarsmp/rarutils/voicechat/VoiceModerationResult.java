package net.rarsmp.rarutils.voicechat;

public record VoiceModerationResult(
        boolean allowed,
        String transcript,
        String reason,
        String severity
) {
    public static VoiceModerationResult allowed(String transcript) {
        return new VoiceModerationResult(true, transcript, "", "");
    }

    public static VoiceModerationResult blocked(String transcript, String reason, String severity) {
        return new VoiceModerationResult(false, transcript, reason == null ? "Voice violation" : reason,
                severity == null ? "high" : severity);
    }
}
