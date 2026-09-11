package net.rarsmp.rarutils.team;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

public final class Team {

    private final String id;
    private String displayName;
    private UUID ownerUuid;
    private final LinkedHashSet<UUID> members;
    private boolean pvpEnabled;
    private TeamHome home;

    public Team(String id, String displayName, UUID ownerUuid, LinkedHashSet<UUID> members,
                boolean pvpEnabled, TeamHome home) {
        this.id = id;
        this.displayName = displayName;
        this.ownerUuid = ownerUuid;
        this.members = members;
        this.pvpEnabled = pvpEnabled;
        this.home = home;
    }

    public String id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public UUID ownerUuid() {
        return ownerUuid;
    }

    public void setOwnerUuid(UUID ownerUuid) {
        this.ownerUuid = ownerUuid;
    }

    public LinkedHashSet<UUID> members() {
        return members;
    }

    public boolean isMember(UUID uuid) {
        return members.contains(uuid);
    }

    public boolean isOwner(UUID uuid) {
        return ownerUuid.equals(uuid);
    }

    public boolean pvpEnabled() {
        return pvpEnabled;
    }

    public void setPvpEnabled(boolean pvpEnabled) {
        this.pvpEnabled = pvpEnabled;
    }

    public TeamHome home() {
        return home;
    }

    public void setHome(TeamHome home) {
        this.home = home;
    }

    public boolean hasHome() {
        return home != null;
    }

    public Set<UUID> memberSnapshot() {
        return new LinkedHashSet<>(members);
    }
}
