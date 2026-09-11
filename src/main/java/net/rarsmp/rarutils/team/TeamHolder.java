package net.rarsmp.rarutils.team;

import org.bukkit.Location;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.UUID;

public final class TeamHolder implements InventoryHolder {

    public enum View {
        NO_TEAM,
        INVITES,
        INVITE_CONFIRM,
        MAIN,
        MEMBER_EDIT,
        CONFIRM,
        ENDERCHEST,
        ADMIN
    }

    public enum InviteScope {
        RECEIVED,
        OUTGOING
    }

    public enum ConfirmAction {
        ACCEPT_INVITE,
        KICK,
        TRANSFER_OWNER,
        LEAVE,
        DISBAND,
        DELETE
    }

    private Inventory inventory;
    private final View view;
    private final String teamId;
    private final int page;
    private final TeamSort sort;
    private final String search;
    private final UUID targetMember;
    private final InviteScope inviteScope;
    private final ConfirmAction confirmAction;
    private final UUID adminTargetUuid;
    private final String adminTargetName;

    public TeamHolder(View view) {
        this(view, "", 0, TeamSort.NAME_A_TO_Z, "", null, InviteScope.RECEIVED, null, null, null);
    }

    public TeamHolder(View view, String teamId, int page, TeamSort sort, String search,
                      UUID targetMember, InviteScope inviteScope, ConfirmAction confirmAction,
                      UUID adminTargetUuid, String adminTargetName) {
        this.view = view;
        this.teamId = teamId == null ? "" : teamId;
        this.page = page;
        this.sort = sort == null ? TeamSort.NAME_A_TO_Z : sort;
        this.search = search == null ? "" : search;
        this.targetMember = targetMember;
        this.inviteScope = inviteScope == null ? InviteScope.RECEIVED : inviteScope;
        this.confirmAction = confirmAction;
        this.adminTargetUuid = adminTargetUuid;
        this.adminTargetName = adminTargetName;
    }

    public void bind(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public View view() {
        return view;
    }

    public String teamId() {
        return teamId;
    }

    public int page() {
        return page;
    }

    public TeamSort sort() {
        return sort;
    }

    public String search() {
        return search;
    }

    public UUID targetMember() {
        return targetMember;
    }

    public InviteScope inviteScope() {
        return inviteScope;
    }

    public ConfirmAction confirmAction() {
        return confirmAction;
    }

    public UUID adminTargetUuid() {
        return adminTargetUuid;
    }

    public String adminTargetName() {
        return adminTargetName;
    }
}
