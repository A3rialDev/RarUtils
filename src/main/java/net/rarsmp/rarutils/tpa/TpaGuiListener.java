package net.rarsmp.rarutils.tpa;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class TpaGuiListener implements Listener {

    private final RarUtils plugin;

    public TpaGuiListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!(event.getInventory().getHolder() instanceof TpaGuiHolder holder)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        event.setCancelled(true);
        if (!GuiUtil.hasTopInventoryItem(event)) {
            return;
        }
        SoundUtil.play(player, plugin.getTpaConfig(), "gui-click");

        if (holder.getGuiType() == TpaGuiHolder.GuiType.SEND) {
            handleSendGui(player, event.getRawSlot(), holder);
        } else {
            handleAcceptGui(player, event.getRawSlot(), holder);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (plugin.getTpaRequestService() == null) {
            return;
        }
        plugin.getTpaRequestService().loadPlayerState(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        plugin.getTpaTeleportService().cancelTeleport(player, false);
        plugin.getTpaRequestService().clearPlayer(player.getUniqueId());
    }

    private void handleSendGui(Player sender, int slot, TpaGuiHolder holder) {
        int cancelSlot = plugin.getTpaConfig().getInt("gui.confirm-send.cancel-button.slot", 10);
        int confirmSlot = plugin.getTpaConfig().getInt("gui.confirm-send.confirm-button.slot", 16);

        if (slot == cancelSlot) {
            sender.closeInventory();
            SoundUtil.play(sender, plugin.getTpaConfig(), "deny");
            return;
        }
        if (slot != confirmSlot) {
            return;
        }
        sender.closeInventory();

        Player target = plugin.getServer().getPlayer(holder.getTargetUuid());
        if (target == null || !target.isOnline()) {
            MessageUtil.sendFeature(sender, plugin.getTpaConfig(), "player-not-found");
            return;
        }
        if (plugin.getTpaRequestService().hasPendingRequest(sender.getUniqueId(), target.getUniqueId())) {
            MessageUtil.sendFeature(sender, plugin.getTpaConfig(), "already-has-request");
            return;
        }
        if (isInCombat(target)) {
            MessageUtil.sendFeature(sender, plugin.getTpaConfig(), "in-combat", "{player}", target.getName());
            return;
        }

        deliverRequest(sender, target, holder.getSendType());
    }

    private void handleAcceptGui(Player acceptor, int slot, TpaGuiHolder holder) {
        int denySlot = plugin.getTpaConfig().getInt("gui.confirm-accept.cancel-button.slot", 10);
        int acceptSlot = plugin.getTpaConfig().getInt("gui.confirm-accept.confirm-button.slot", 16);
        TpaRequest request = plugin.getTpaRequestService().getRequestById(holder.getRequestId());

        if (slot == denySlot) {
            acceptor.closeInventory();
            if (request == null) {
                MessageUtil.sendFeature(acceptor, plugin.getTpaConfig(), "request-does-not-exist");
                return;
            }
            denyRequest(acceptor, request);
            return;
        }
        if (slot != acceptSlot) {
            return;
        }
        acceptor.closeInventory();
        if (request == null || request.isExpired()) {
            MessageUtil.sendFeature(acceptor, plugin.getTpaConfig(), "request-does-not-exist");
            SoundUtil.play(acceptor, plugin.getTpaConfig(), "expire");
            return;
        }
        SoundUtil.play(acceptor, plugin.getTpaConfig(), "confirm");
        acceptRequest(acceptor, request);
    }

    public void acceptRequest(Player acceptor, TpaRequest request) {
        TpaRequest claimed = plugin.getTpaRequestService().claimRequest(request.getId());
        if (claimed == null) {
            MessageUtil.sendFeature(acceptor, plugin.getTpaConfig(), "request-does-not-exist");
            return;
        }
        request = claimed;

        MessageUtil.sendFeature(acceptor, plugin.getTpaConfig(), "request-accepted-receiver", "{player}", request.getSenderName());
        Player sender = plugin.getServer().getPlayer(request.getSenderUuid());
        if (sender != null) {
            MessageUtil.sendFeature(sender, plugin.getTpaConfig(), "request-accepted-sender", "{player}", acceptor.getName());
        }

        Player movingPlayer = request.getType() == TpaType.TPA ? sender : acceptor;
        if (movingPlayer != null) {
            plugin.getTpaTeleportService().startCountdown(movingPlayer, request);
        }
    }

    private void denyRequest(Player denier, TpaRequest request) {
        MessageUtil.sendFeature(denier, plugin.getTpaConfig(), "request-denied-receiver");
        SoundUtil.play(denier, plugin.getTpaConfig(), "deny");
        plugin.getTpaRequestService().removeRequest(request.getId());
    }

    private void deliverRequest(Player sender, Player target, TpaType type) {
        if (plugin.getPlayerSettingsService() != null
                && !plugin.getPlayerSettingsService().getBooleanOrDefault(target, "tpa-requests", true)) {
            MessageUtil.sendFeature(sender, plugin.getTpaConfig(), "player-not-found");
            return;
        }
        TpaRequest request = plugin.getTpaRequestService().createRequest(
                sender.getUniqueId(), target.getUniqueId(), sender.getName(), target.getName(), type);
        plugin.getTpaRequestService().setSendCooldown(sender.getUniqueId());
        SoundUtil.play(sender, plugin.getTpaConfig(), "confirm");

        String sentKey = type == TpaType.TPA ? "request-sent" : "request-sent-tpahere";
        String receivedKey = type == TpaType.TPA ? "request-received-tpa" : "request-received-tpahere";
        MessageUtil.sendFeature(sender, plugin.getTpaConfig(), sentKey, "{player}", target.getName());
        plugin.getTpaGuiService().sendClickableRequest(target, sender.getName(), "/tpaccept " + sender.getName(), receivedKey);
        SoundUtil.play(target, plugin.getTpaConfig(), "incoming-request");
        plugin.getTpaRequestService().tryAutoAccept(target, request);
    }

    private boolean isInCombat(Player player) {
        return plugin.getFeatureManager().isEnabled("combat")
                && plugin.getCombatService() != null
                && !plugin.getCombatService().canBypassCombat(player)
                && plugin.getCombatService().isInCombat(player);
    }
}
