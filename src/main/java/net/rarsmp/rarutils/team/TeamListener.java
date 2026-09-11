package net.rarsmp.rarutils.team;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.Optional;
import java.util.UUID;

public final class TeamListener implements Listener {

    private final RarUtils plugin;

    public TeamListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = false)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof TeamHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        int topSize = event.getView().getTopInventory().getSize();
        int rawSlot = event.getRawSlot();
        if (rawSlot < 0 || rawSlot >= topSize) {
            if (holder.view() == TeamHolder.View.ENDERCHEST) {
                return;
            }
            return;
        }

        if (holder.view() != TeamHolder.View.ENDERCHEST) {
            event.setCancelled(true);
            if (GuiUtil.isEmpty(event.getView().getTopInventory().getItem(rawSlot))) {
                return;
            }
        }

        TeamGuiService gui = plugin.getTeamGuiService();
        TeamService service = plugin.getTeamService();
        FileConfiguration config = plugin.getTeamConfig();
        boolean pageTurn = holder.view() == TeamHolder.View.INVITES
                && (rawSlot == gui.invitesPrevSlot() || rawSlot == gui.invitesNextSlot());
        if (!pageTurn) {
            SoundUtil.play(player, config, "ui-click");
        }

        switch (holder.view()) {
            case NO_TEAM -> handleNoTeam(player, gui, rawSlot);
            case INVITES -> handleInvites(player, gui, service, holder, rawSlot);
            case INVITE_CONFIRM -> handleInviteConfirm(player, gui, service, holder, rawSlot);
            case MAIN -> handleMain(player, gui, service, holder, rawSlot);
            case MEMBER_EDIT -> handleMemberEdit(player, gui, service, holder, rawSlot);
            case CONFIRM -> handleConfirm(player, gui, service, holder, rawSlot);
            case ADMIN -> {
            }
            case ENDERCHEST -> {
            }
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        if (!(event.getInventory().getHolder() instanceof TeamHolder holder)) {
            return;
        }
        if (holder.view() != TeamHolder.View.ENDERCHEST) {
            return;
        }
        Inventory inventory = event.getInventory();
        ItemStack[] contents = new ItemStack[27];
        for (int i = 0; i < 27; i++) {
            ItemStack item = inventory.getItem(i);
            contents[i] = item != null ? item.clone() : null;
        }
        plugin.getTeamService().saveEnderChest(holder.teamId(), contents);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTeamDamage(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player attacker) || !(event.getEntity() instanceof Player victim)) {
            return;
        }
        if (!plugin.getTeamService().canTeamDamage(attacker.getUniqueId(), victim.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.getTeamSignService().cleanup(event.getPlayer());
        if (plugin.getTeamTeleportService().isTeleporting(event.getPlayer())) {
            plugin.getTeamTeleportService().cancelTeleport(event.getPlayer(), false);
        }
    }

    private void handleNoTeam(Player player, TeamGuiService gui, int slot) {
        if (gui.isNoTeamDecorationSlot(slot)) {
            return;
        }
        if (slot == gui.noTeamCreateSlot()) {
            plugin.getTeamSignService().openCreateTeam(player);
            return;
        }
        if (slot == gui.noTeamInvitesSlot()) {
            gui.openInvites(player, 0);
        }
    }

    private void handleInvites(Player player, TeamGuiService gui, TeamService service,
                               TeamHolder holder, int slot) {
        if (slot == gui.invitesCloseSlot()) {
            player.closeInventory();
            gui.openMenu(player);
            return;
        }
        if (slot == gui.invitesPrevSlot() && holder.page() > 0) {
            SoundUtil.play(player, plugin.getTeamConfig(), "page-turn");
            gui.openInvites(player, holder.page() - 1, holder.inviteScope());
            return;
        }
        if (slot == gui.invitesNextSlot()) {
            int perPage = gui.invitesContentSlots();
            int size = holder.inviteScope() == TeamHolder.InviteScope.OUTGOING
                    ? service.getTeamByMember(player.getUniqueId())
                    .map(team -> service.getOutgoingInvites(team.id()).size())
                    .orElse(0)
                    : service.getInvitesFor(player.getUniqueId()).size();
            int pages = Math.max(1, (size + perPage - 1) / perPage);
            if (holder.page() + 1 < pages) {
                SoundUtil.play(player, plugin.getTeamConfig(), "page-turn");
                gui.openInvites(player, holder.page() + 1, holder.inviteScope());
            }
            return;
        }
        if (slot < gui.invitesContentSlots()) {
            int index = holder.page() * gui.invitesContentSlots() + slot;
            if (holder.inviteScope() == TeamHolder.InviteScope.OUTGOING) {
                return;
            }
            var invites = service.getInvitesFor(player.getUniqueId());
            if (index >= 0 && index < invites.size()) {
                gui.openInviteConfirm(player, invites.get(index).teamId());
            }
        }
    }

    private void handleInviteConfirm(Player player, TeamGuiService gui, TeamService service,
                                     TeamHolder holder, int slot) {
        if (slot == gui.confirmCancelSlot()) {
            gui.openInvites(player, 0);
            return;
        }
        if (slot == gui.confirmConfirmSlot()) {
            if (service.acceptInvite(player, holder.teamId())) {
                player.closeInventory();
                service.getTeamByMember(player.getUniqueId()).ifPresent(team ->
                        gui.openMain(player, team.id(), 0, TeamSort.NAME_A_TO_Z, ""));
            } else {
                gui.openInvites(player, 0);
            }
        }
    }

    private void handleMain(Player player, TeamGuiService gui, TeamService service,
                            TeamHolder holder, int slot) {
        Optional<Team> teamOpt = service.getTeamById(holder.teamId());
        if (teamOpt.isEmpty()) {
            gui.openNoTeam(player);
            return;
        }
        Team team = teamOpt.get();

        if (slot < gui.mainContentSlots()) {
            var pageMembers = service.membersForGuiPage(
                    team, holder.sort(), holder.search(), holder.page(), gui.mainContentSlots());
            if (slot < 0 || slot >= pageMembers.size()) {
                return;
            }
            UUID target = pageMembers.get(slot);
            if (!team.isOwner(player.getUniqueId())) {
                MessageUtil.sendFeature(player, plugin.getTeamConfig(), "cannot-edit-member");
                return;
            }
            if (target.equals(player.getUniqueId())) {
                MessageUtil.sendFeature(player, plugin.getTeamConfig(), "cannot-edit-self");
                return;
            }
            if (team.isOwner(target)) {
                MessageUtil.sendFeature(player, plugin.getTeamConfig(), "cannot-edit-member");
                return;
            }
            gui.openMemberEdit(player, holder.teamId(), target);
            return;
        }

        if (slot == gui.mainCloseSlot()) {
            player.closeInventory();
            return;
        }
        if (slot == gui.mainSearchSlot()) {
            plugin.getTeamSignService().openMemberSearch(player, holder);
            return;
        }
        if (slot == gui.mainSortSlot()) {
            gui.openMain(player, holder.teamId(), holder.page(), holder.sort().next(), holder.search());
            return;
        }
        if (slot == gui.mainInfoSlot()) {
            gui.openMain(player, holder.teamId(), holder.page(), holder.sort(), holder.search());
            return;
        }
        if (slot == gui.mainHomeSlot()) {
            player.closeInventory();
            plugin.getTeamTeleportService().beginHomeTeleport(player);
            return;
        }
        if (slot == gui.mainPvpSlot()) {
            if (!team.isOwner(player.getUniqueId())) {
                return;
            }
            service.setPvp(player, !team.pvpEnabled());
            Bukkit.getScheduler().runTask(plugin, () ->
                    gui.openMain(player, holder.teamId(), holder.page(), holder.sort(), holder.search()));
            return;
        }
        if (slot == gui.mainInvitesSlot()) {
            if (team.isOwner(player.getUniqueId())) {
                gui.openInvites(player, 0, TeamHolder.InviteScope.OUTGOING);
            } else {
                gui.openInvites(player, 0);
            }
        }
    }

    private void handleMemberEdit(Player player, TeamGuiService gui, TeamService service,
                                  TeamHolder holder, int slot) {
        Optional<Team> teamOpt = service.getTeamById(holder.teamId());
        if (teamOpt.isEmpty() || !teamOpt.get().isOwner(player.getUniqueId())) {
            gui.openMenu(player);
            return;
        }
        UUID target = holder.targetMember();
        if (target == null) {
            return;
        }
        if (slot == gui.memberBackSlot()) {
            gui.openMain(player, holder.teamId(), 0, holder.sort(), holder.search());
            return;
        }
        if (slot == gui.memberKickSlot()) {
            gui.openConfirm(player, TeamHolder.ConfirmAction.KICK, holder.teamId(), target);
            return;
        }
        if (slot == gui.memberLeaderSlot()) {
            gui.openConfirm(player, TeamHolder.ConfirmAction.TRANSFER_OWNER, holder.teamId(), target);
        }
    }

    private void handleConfirm(Player player, TeamGuiService gui, TeamService service,
                               TeamHolder holder, int slot) {
        if (slot == gui.confirmCancelSlot()) {
            if (holder.confirmAction() == TeamHolder.ConfirmAction.LEAVE
                    || holder.confirmAction() == TeamHolder.ConfirmAction.DISBAND
                    || holder.confirmAction() == TeamHolder.ConfirmAction.DELETE) {
                player.closeInventory();
            } else if (holder.targetMember() != null) {
                gui.openMemberEdit(player, holder.teamId(), holder.targetMember());
            } else {
                gui.openInvites(player, 0);
            }
            return;
        }
        if (slot != gui.confirmConfirmSlot()) {
            return;
        }
        switch (holder.confirmAction()) {
            case ACCEPT_INVITE -> {
                if (service.acceptInvite(player, holder.teamId())) {
                    service.getTeamByMember(player.getUniqueId()).ifPresent(team ->
                            gui.openMain(player, team.id(), 0, TeamSort.NAME_A_TO_Z, ""));
                }
            }
            case KICK -> {
                if (holder.targetMember() != null && service.kickMember(player, holder.targetMember())) {
                    gui.openMain(player, holder.teamId(), 0, holder.sort(), holder.search());
                }
            }
            case TRANSFER_OWNER -> {
                if (holder.targetMember() != null && service.transferOwner(player, holder.targetMember())) {
                    gui.openMain(player, holder.teamId(), 0, holder.sort(), holder.search());
                }
            }
            case LEAVE -> {
                if (service.leaveTeam(player)) {
                    player.closeInventory();
                }
            }
            case DISBAND, DELETE -> {
                if (service.disbandTeam(player)) {
                    player.closeInventory();
                }
            }
        }
    }
}
