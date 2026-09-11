package net.rarsmp.rarutils.team;

import io.papermc.paper.event.packet.UncheckedSignChangeEvent;
import io.papermc.paper.event.player.PlayerOpenSignEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SignInputVisibility;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class TeamSignListener implements Listener {

    private final RarUtils plugin;

    public TeamSignListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerOpenSign(PlayerOpenSignEvent event) {
        TeamSignService.PendingSign session = plugin.getTeamSignService().getPending(event.getPlayer().getUniqueId());
        if (session != null && !session.virtualSign()) {
            plugin.getTeamSignService().markEditorOpened(event.getPlayer().getUniqueId());
            SignInputVisibility.hidePhysicalSign(session.signLocation());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onUncheckedSignChange(UncheckedSignChangeEvent event) {
        Player player = event.getPlayer();
        TeamSignService signService = plugin.getTeamSignService();
        TeamSignService.PendingSign session = signService.getPending(player.getUniqueId());
        if (session == null || !session.virtualSign()) {
            return;
        }
        if (!matchesSession(event, session)) {
            return;
        }
        event.setCancelled(true);
        if (!signService.canSubmit(player.getUniqueId()) && !isLayoutOnly(event, signService)) {
            return;
        }

        String value = collectInput(event, signService);
        TeamSignService.PendingSign consumed = signService.consume(player);
        plugin.getServer().getScheduler().runTask(plugin, () -> handleResult(player, consumed, value));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSignChange(SignChangeEvent event) {
        Player player = event.getPlayer();
        TeamSignService signService = plugin.getTeamSignService();
        TeamSignService.PendingSign session = signService.getPending(player.getUniqueId());
        if (session == null || session.virtualSign()) {
            return;
        }
        if (!event.getBlock().getLocation().equals(session.signLocation())) {
            return;
        }
        if (!signService.canSubmit(player.getUniqueId())) {
            return;
        }

        StringBuilder input = new StringBuilder();
        for (int i = 0; i < event.lines().size(); i++) {
            String text = PlainTextComponentSerializer.plainText().serialize(event.lines().get(i)).trim();
            if (!signService.isInputLine(text)) {
                continue;
            }
            if (!input.isEmpty()) {
                input.append(' ');
            }
            input.append(text);
        }

        Location signLocation = session.signLocation().clone();
        TeamSignService.PendingSign consumed = signService.consume(player);
        signService.restoreBlock(signLocation);

        String value = input.toString().trim();
        plugin.getServer().getScheduler().runTask(plugin, () -> handleResult(player, consumed, value));
    }

    private static boolean matchesSession(UncheckedSignChangeEvent event, TeamSignService.PendingSign session) {
        var position = event.getEditedBlockPosition();
        Location location = session.signLocation();
        return position.blockX() == location.getBlockX()
                && position.blockY() == location.getBlockY()
                && position.blockZ() == location.getBlockZ();
    }

    private static String collectInput(UncheckedSignChangeEvent event, TeamSignService signService) {
        StringBuilder input = new StringBuilder();
        for (int i = 0; i < event.lines().size(); i++) {
            String text = PlainTextComponentSerializer.plainText().serialize(event.lines().get(i)).trim();
            if (!signService.isInputLine(text)) {
                continue;
            }
            if (!input.isEmpty()) {
                input.append(' ');
            }
            input.append(text);
        }
        return input.toString().trim();
    }

    private static boolean isLayoutOnly(UncheckedSignChangeEvent event, TeamSignService signService) {
        return collectInput(event, signService).isBlank();
    }

    private void handleResult(Player player, TeamSignService.PendingSign session, String value) {
        if (session == null) {
            return;
        }
        switch (session.mode()) {
            case CREATE_TEAM -> {
                if (value.isBlank()) {
                    plugin.getTeamGuiService().openNoTeam(player);
                    return;
                }
                TeamService.NameValidation validation = plugin.getTeamService().validateName(value);
                if (!validation.valid()) {
                    MessageUtil.sendFeature(player, plugin.getTeamConfig(), validation.messageKey());
                    plugin.getTeamSignService().openCreateTeam(player);
                    return;
                }
                if (plugin.getTeamService().createTeam(player, value)) {
                    plugin.getTeamService().getTeamByMember(player.getUniqueId()).ifPresent(team ->
                            plugin.getTeamGuiService().openMain(player, team.id(), 0, TeamSort.NAME_A_TO_Z, ""));
                } else {
                    plugin.getTeamGuiService().openNoTeam(player);
                }
            }
            case SEARCH_MEMBERS -> plugin.getTeamGuiService().openMain(
                    player, session.teamId(), 0, session.sort(), value);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.getTeamSignService().cleanup(event.getPlayer());
    }
}
