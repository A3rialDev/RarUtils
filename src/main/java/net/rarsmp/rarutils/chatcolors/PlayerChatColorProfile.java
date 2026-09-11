package net.rarsmp.rarutils.chatcolors;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class PlayerChatColorProfile {

    private final UUID uuid;
    private final Set<String> owned = new HashSet<>();
    private String selected = "";

    public PlayerChatColorProfile(UUID uuid, Set<String> owned, String selected) {
        this.uuid = uuid;
        this.owned.addAll(owned);
        this.selected = selected == null ? "" : selected;
    }

    public UUID uuid() {
        return uuid;
    }

    public Set<String> owned() {
        return owned;
    }

    public String selected() {
        return selected;
    }

    public void selected(String selected) {
        this.selected = selected == null ? "" : selected;
    }
}
