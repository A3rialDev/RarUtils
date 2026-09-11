package net.rarsmp.rarutils.killeffects;

import java.util.Set;
import java.util.UUID;

public final class PlayerKillEffectProfile {

    private final UUID uuid;
    private final Set<String> owned;
    private String selected;

    public PlayerKillEffectProfile(UUID uuid, Set<String> owned, String selected) {
        this.uuid = uuid;
        this.owned = owned;
        this.selected = selected;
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
