package net.rarsmp.rarutils.chatfilter;

import net.rarsmp.rarutils.service.ChatFilterService;

public enum ChatViolationFilter {
    ALL,
    RECENT,
    ONLINE;

    public ChatViolationFilter next() {
        ChatViolationFilter[] values = values();
        return values[(ordinal() + 1) % values.length];
    }

    public String displayName() {
        return switch (this) {
            case RECENT -> "Recent";
            case ONLINE -> "Online";
            default -> "All";
        };
    }

    public boolean matches(ChatViolation violation, ChatFilterService.FilterContext context) {
        return switch (this) {
            case ALL -> true;
            case RECENT -> violation.timestamp() >= context.recentCutoff();
            case ONLINE -> context.isOnline(violation.playerUuid());
        };
    }
}
