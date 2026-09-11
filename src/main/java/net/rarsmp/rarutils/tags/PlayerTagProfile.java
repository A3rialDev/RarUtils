package net.rarsmp.rarutils.tags;

import java.util.Set;
import java.util.UUID;

public final class PlayerTagProfile {

    private final UUID uuid;
    private final Set<String> owned;
    private final Set<String> favorites;
    private String selected;

    public PlayerTagProfile(UUID uuid, Set<String> owned, Set<String> favorites, String selected) {
        this.uuid = uuid;
        this.owned = owned;
        this.favorites = favorites;
        this.selected = selected;
    }

    public UUID uuid() {
        return uuid;
    }

    public Set<String> owned() {
        return owned;
    }

    public Set<String> favorites() {
        return favorites;
    }

    public String selected() {
        return selected;
    }

    public void selected(String selected) {
        this.selected = selected == null ? "" : selected;
    }
}
