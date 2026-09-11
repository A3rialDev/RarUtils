package net.rarsmp.rarutils.team;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.SignInputLayout;
import net.rarsmp.rarutils.util.SignInputVisibility;
import io.papermc.paper.math.Position;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class TeamSignService {

    public enum SignMode {
        CREATE_TEAM,
        SEARCH_MEMBERS
    }

    public record PendingSign(
            SignMode mode,
            Location signLocation,
            String teamId,
            int page,
            TeamSort sort,
            String previousSearch,
            boolean virtualSign
    ) {
    }

    private static final long SUBMIT_DELAY_MS = 400L;

    private final RarUtils plugin;
    private final Map<UUID, PendingSign> pending = new ConcurrentHashMap<>();
    private final Map<UUID, Long> editorOpenedAt = new ConcurrentHashMap<>();

    public TeamSignService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void openCreateTeam(Player player) {
        openVirtualSign(player, SignMode.CREATE_TEAM, "", 0, TeamSort.NAME_A_TO_Z, "");
    }

    public void openMemberSearch(Player player, TeamHolder holder) {
        openSign(player, SignMode.SEARCH_MEMBERS, holder.teamId(), holder.page(), holder.sort(), holder.search());
    }

    private void openVirtualSign(Player player, SignMode mode, String teamId, int page, TeamSort sort, String currentQuery) {
        cleanup(player);

        Location signLocation = findSignLocation(player);
        restoreBlock(signLocation);

        BlockData data = Bukkit.createBlockData(Material.OAK_SIGN);
        if (data.createBlockState() instanceof Sign signState) {
            SignInputLayout.apply(signState.getSide(Side.FRONT), currentQuery);
            player.sendBlockUpdate(signLocation, signState);
        }

        PendingSign session = new PendingSign(mode, signLocation.clone(), teamId, page, sort, currentQuery, true);
        Position position = Position.block(signLocation.getBlockX(), signLocation.getBlockY(), signLocation.getBlockZ());
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            pending.put(player.getUniqueId(), session);
            markEditorOpened(player.getUniqueId());
            player.openVirtualSign(position, Side.FRONT);
        }, 2L);
    }

    private void openSign(Player player, SignMode mode, String teamId, int page, TeamSort sort, String currentQuery) {
        cleanup(player);

        Location signLocation = findSignLocation(player);
        Block block = signLocation.getBlock();
        block.setType(Material.OAK_SIGN, false);

        Sign sign = (Sign) block.getState();
        SignSide side = sign.getSide(Side.FRONT);
        SignInputLayout.apply(side, currentQuery);
        sign.update(true, false);
        SignInputVisibility.hidePhysicalSign(signLocation);

        PendingSign session = new PendingSign(mode, signLocation.clone(), teamId, page, sort, currentQuery, false);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                restoreBlock(signLocation);
                return;
            }
            pending.put(player.getUniqueId(), session);
            SignInputVisibility.hidePhysicalSign(signLocation);
            Block freshBlock = signLocation.getBlock();
            if (freshBlock.getState() instanceof Sign freshSign) {
                player.openSign(freshSign, Side.FRONT);
            }
        }, 2L);
    }

    public void markEditorOpened(UUID playerUuid) {
        if (pending.containsKey(playerUuid)) {
            editorOpenedAt.put(playerUuid, System.currentTimeMillis());
        }
    }

    public boolean canSubmit(UUID playerUuid) {
        Long opened = editorOpenedAt.get(playerUuid);
        return opened != null && System.currentTimeMillis() - opened >= SUBMIT_DELAY_MS;
    }

    public PendingSign consume(Player player) {
        editorOpenedAt.remove(player.getUniqueId());
        PendingSign session = pending.remove(player.getUniqueId());
        if (session != null && session.virtualSign()) {
            restoreClientSign(player, session.signLocation());
        }
        return session;
    }

    public PendingSign getPending(UUID playerUuid) {
        return pending.get(playerUuid);
    }

    public void cleanup(Player player) {
        editorOpenedAt.remove(player.getUniqueId());
        PendingSign session = pending.remove(player.getUniqueId());
        if (session != null) {
            restoreBlock(session.signLocation());
            if (session.virtualSign()) {
                restoreClientSign(player, session.signLocation());
            }
        }
    }

    public void restoreClientSign(Player player, Location location) {
        if (player == null || location == null || location.getWorld() == null) {
            return;
        }
        player.sendBlockChange(location, Material.AIR.createBlockData());
    }

    public void restoreBlock(Location location) {
        if (location == null || location.getWorld() == null) {
            return;
        }
        Block block = location.getBlock();
        if (block.getType() == Material.OAK_SIGN || block.getType() == Material.OAK_WALL_SIGN) {
            block.setType(Material.AIR, false);
        }
    }

    public boolean isInputLine(String text) {
        return !SignInputLayout.isMetaLine(text);
    }

    private Location findSignLocation(Player player) {
        Location base = player.getLocation();
        for (int offset = 2; offset <= 5; offset++) {
            Location candidate = new Location(base.getWorld(), base.getBlockX(), base.getBlockY() + offset, base.getBlockZ());
            if (candidate.getBlock().getType().isAir()) {
                return candidate.getBlock().getLocation();
            }
        }
        return new Location(base.getWorld(), base.getBlockX(), base.getBlockY() + 2, base.getBlockZ()).getBlock().getLocation();
    }
}
