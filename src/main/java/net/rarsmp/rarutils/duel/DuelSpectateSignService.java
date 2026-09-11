package net.rarsmp.rarutils.duel;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class DuelSpectateSignService {

    private final RarUtils plugin;
    private final Map<UUID, PendingSearch> pending = new ConcurrentHashMap<>();

    public DuelSpectateSignService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void openSearch(Player player, int page, DuelSpectateSort sort, String currentQuery) {
        cleanup(player);
        Location signLocation = findSignLocation(player);
        Block block = signLocation.getBlock();
        block.setType(Material.OAK_SIGN, false);

        Sign sign = (Sign) block.getState();
        SignSide side = sign.getSide(Side.FRONT);
        side.line(0, Component.empty());
        side.line(1, Component.text("Search", NamedTextColor.GRAY));
        side.line(2, Component.empty());
        side.line(3, Component.empty());
        if (currentQuery != null && !currentQuery.isBlank()) {
            side.line(0, Component.text(currentQuery, NamedTextColor.WHITE));
        }
        sign.update(true, false);

        PendingSearch session = new PendingSearch(signLocation.clone(), page, sort, currentQuery);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                restoreBlock(signLocation);
                return;
            }
            pending.put(player.getUniqueId(), session);
            if (signLocation.getBlock().getState() instanceof Sign freshSign) {
                player.openSign(freshSign, Side.FRONT);
            }
        }, 1L);
    }

    public boolean hasPending(UUID playerId) {
        return pending.containsKey(playerId);
    }

    public Location pendingLocation(UUID playerId) {
        PendingSearch session = pending.get(playerId);
        return session != null ? session.signLocation() : null;
    }

    public boolean handleSubmit(Player player, String[] lines) {
        PendingSearch session = pending.remove(player.getUniqueId());
        if (session == null) {
            return false;
        }
        restoreBlock(session.signLocation());
        String query = "";
        if (lines != null) {
            for (String line : lines) {
                if (line != null && !line.isBlank()) {
                    query = line.trim();
                    break;
                }
            }
        }
        plugin.getDuelSpectateGuiService().markNavigating(player);
        plugin.getDuelSpectateGuiService().open(player, session.page(), query);
        return true;
    }

    public void cleanup(Player player) {
        PendingSearch session = pending.remove(player.getUniqueId());
        if (session != null) {
            restoreBlock(session.signLocation());
        }
    }

    private Location findSignLocation(Player player) {
        Location base = player.getLocation().getBlock().getLocation().add(0, 2, 0);
        Block block = base.getBlock();
        if (!block.getType().isAir()) {
            base = player.getLocation().getBlock().getLocation().add(1, 2, 0);
        }
        return base;
    }

    private void restoreBlock(Location location) {
        Block block = location.getBlock();
        if (block.getState() instanceof Sign) {
            block.setType(Material.AIR, false);
        }
    }

    public record PendingSearch(Location signLocation, int page, DuelSpectateSort sort, String previousSearch) {
    }
}
