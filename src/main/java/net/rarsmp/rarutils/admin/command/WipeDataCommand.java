package net.rarsmp.rarutils.admin.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.OfflinePlayer;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Full player-data wipe: inventory, ender chest, XP/health/hunger/effects, OP, LuckPerms,
 * and the vanilla playerdata/stats/advancements files across every world. Two-step confirm.
 */
public final class WipeDataCommand implements CommandExecutor, TabCompleter {

    private static final String PREFIX = "&#FF0000&lWIPE &#888888▶ ";
    private static final long CONFIRM_WINDOW_MS = 20_000L;

    private final RarUtils plugin;
    private final Map<UUID, PendingWipe> pending = new ConcurrentHashMap<>();
    private final Map<UUID, PendingAll> pendingAll = new ConcurrentHashMap<>();

    private record PendingWipe(UUID targetUuid, String targetName, long requestedAt) {
    }

    private record PendingAll(String token, long requestedAt) {
    }

    public WipeDataCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("rarutils.wipedata")) {
            send(sender, "&#FF5555You do not have permission.");
            return true;
        }
        if (args.length < 1) {
            send(sender, "&#AAAAAAUsage: &#FF0000/wipedata &#FFFFFF<player> &#888888[confirm]");
            return true;
        }

        if (args[0].equalsIgnoreCase("all")) {
            handleWipeAll(sender, args);
            return true;
        }

        String targetName = args[0];
        @SuppressWarnings("deprecation")
        OfflinePlayer target = Bukkit.getOfflinePlayer(targetName);
        if (!target.hasPlayedBefore() && Bukkit.getPlayerExact(targetName) == null) {
            send(sender, "&#FF5555Player not found: &#FFFFFF" + targetName);
            return true;
        }
        UUID targetUuid = target.getUniqueId();
        String resolvedName = target.getName() != null ? target.getName() : targetName;
        UUID senderKey = sender instanceof Player p ? p.getUniqueId()
                : new UUID(0L, 0L);

        boolean confirm = args.length >= 2 && args[1].equalsIgnoreCase("confirm");
        if (!confirm) {
            pending.put(senderKey, new PendingWipe(targetUuid, resolvedName, System.currentTimeMillis()));
            send(sender, "&#FF5555This ERASES all of &#FFFFFF" + resolvedName + "&#FF5555's data:");
            send(sender, "&#AAAAAAinventory, ender chest, XP, OP, LuckPerms, and vanilla save files.");
            send(sender, "&#FFFFFFType &#FF0000/wipedata " + resolvedName + " confirm &#FFFFFFwithin 20s to proceed.");
            return true;
        }

        PendingWipe pendingWipe = pending.remove(senderKey);
        if (pendingWipe == null || !pendingWipe.targetUuid.equals(targetUuid)
                || System.currentTimeMillis() - pendingWipe.requestedAt > CONFIRM_WINDOW_MS) {
            send(sender, "&#FF5555No pending wipe for that player — run &#FFFFFF/wipedata " + resolvedName + " &#FF5555first.");
            return true;
        }

        performWipe(sender, targetUuid, resolvedName);
        return true;
    }

    /** Mass wipe of every player who ever joined. Ops-only; skips ops/staff; random-token confirm. */
    private void handleWipeAll(CommandSender sender, String[] args) {
        if (!sender.isOp()) {
            send(sender, "&#FF5555Only server operators can wipe ALL player data.");
            return;
        }
        UUID senderKey = sender instanceof Player p ? p.getUniqueId() : new UUID(0L, 0L);

        if (args.length < 2) {
            String token = Integer.toHexString(new java.security.SecureRandom().nextInt(0x10000, 0xFFFFF));
            pendingAll.put(senderKey, new PendingAll(token, System.currentTimeMillis()));
            long affected = 0;
            for (OfflinePlayer p : Bukkit.getOfflinePlayers()) {
                if (p.hasPlayedBefore() && !p.isOp()) {
                    affected++;
                }
            }
            send(sender, "&#FF0000&lDANGER: &#FF5555this wipes data for &#FFFFFF~" + affected
                    + " &#FF5555players (ops/staff skipped).");
            send(sender, "&#AAAAAAThis erases inventories, ender chests, XP, and save files for everyone.");
            send(sender, "&#FFFFFFType &#FF0000/wipedata all " + token + " &#FFFFFFwithin 20s to proceed.");
            return;
        }

        PendingAll pending = pendingAll.remove(senderKey);
        if (pending == null || !pending.token.equals(args[1])
                || System.currentTimeMillis() - pending.requestedAt > CONFIRM_WINDOW_MS) {
            send(sender, "&#FF5555Wrong or expired token — run &#FFFFFF/wipedata all &#FF5555again.");
            return;
        }

        int wiped = 0;
        int skipped = 0;
        for (OfflinePlayer p : Bukkit.getOfflinePlayers()) {
            if (!p.hasPlayedBefore()) {
                continue;
            }
            if (p.isOp()) {
                skipped++;
                continue;
            }
            performWipe(sender, p.getUniqueId(), p.getName() != null ? p.getName() : p.getUniqueId().toString(), true);
            wiped++;
        }
        send(sender, "&#55FF55Mass wipe complete: &#FFFFFF" + wiped + " &#55FF55players wiped, &#FFFFFF"
                + skipped + " &#55FF55ops/staff skipped.");
        plugin.getLogger().warning("[WipeData] " + sender.getName() + " ran WIPE ALL — " + wiped
                + " players wiped, " + skipped + " skipped.");
    }

    private void performWipe(CommandSender sender, UUID uuid, String name) {
        performWipe(sender, uuid, name, false);
    }

    private void performWipe(CommandSender sender, UUID uuid, String name, boolean quiet) {
        List<String> done = new ArrayList<>();

        Player online = Bukkit.getPlayer(uuid);
        if (online != null && online.isOnline()) {
            online.getInventory().clear();
            online.getInventory().setArmorContents(null);
            online.getInventory().setItemInOffHand(null);
            online.getEnderChest().clear();
            online.setLevel(0);
            online.setExp(0f);
            online.setTotalExperience(0);
            online.setFoodLevel(20);
            online.setSaturation(5f);
            var maxHealth = online.getAttribute(Attribute.MAX_HEALTH);
            online.setHealth(maxHealth != null ? maxHealth.getValue() : 20.0);
            for (PotionEffect effect : online.getActivePotionEffects()) {
                online.removePotionEffect(effect.getType());
            }
            online.setGameMode(GameMode.SURVIVAL);
            online.setOp(false);
            done.add("live inventory/enderchest/xp/effects cleared");
        }

        // OfflinePlayer.setOp works whether online or not (edits ops.json)
        Bukkit.getOfflinePlayer(uuid).setOp(false);
        done.add("de-opped");

        // LuckPerms — clear perms + parents back to default
        dispatch("lp user " + uuid + " clear");
        dispatch("lp user " + uuid + " parent clear");
        dispatch("lp user " + uuid + " parent add default");
        done.add("LuckPerms reset to default");

        if (online != null && online.isOnline()) {
            // Kick so the (now-empty) profile is what saves, then delete files
            final Player kickTarget = online;
            Bukkit.getScheduler().runTask(plugin, () ->
                    kickTarget.kick(TextUtil.parse("&#FF0000&lWIPE\n\n&#FFFFFFYour player data has been reset.")));
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                int files = deleteSaveFiles(uuid);
                send(sender, "&#55FF55Deleted &#FFFFFF" + files + " &#55FF55save file(s) after kick.");
            }, 40L);
            done.add("kicked; save files deleted after flush");
        } else {
            int files = deleteSaveFiles(uuid);
            done.add(files + " save file(s) deleted");
        }

        if (!quiet) {
            send(sender, "&#55FF55Wiped &#FFFFFF" + name + "&#55FF55:");
            for (String step : done) {
                send(sender, " &#FF0000• &#AAAAAA" + step);
            }
        }
        plugin.getLogger().warning("[WipeData] " + sender.getName() + " wiped all data for "
                + name + " (" + uuid + ")");
    }

    /** Deletes playerdata/stats/advancements for the uuid across every world folder. */
    private int deleteSaveFiles(UUID uuid) {
        int deleted = 0;
        File base = Bukkit.getWorldContainer();
        String id = uuid.toString();
        File[] worldDirs = base.listFiles(File::isDirectory);
        if (worldDirs == null) {
            return 0;
        }
        for (File world : worldDirs) {
            deleted += deleteIfExists(new File(world, "playerdata/" + id + ".dat"));
            deleted += deleteIfExists(new File(world, "playerdata/" + id + ".dat_old"));
            deleted += deleteIfExists(new File(world, "stats/" + id + ".json"));
            deleted += deleteIfExists(new File(world, "advancements/" + id + ".json"));
        }
        return deleted;
    }

    private static int deleteIfExists(File file) {
        return file.exists() && file.delete() ? 1 : 0;
    }

    private void dispatch(String command) {
        Bukkit.getScheduler().runTask(plugin, () ->
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command));
    }

    private static void send(CommandSender sender, String message) {
        sender.sendMessage(TextUtil.parse(PREFIX + message));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> names = new ArrayList<>();
            String lower = args[0].toLowerCase(Locale.ROOT);
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (online.getName().toLowerCase(Locale.ROOT).startsWith(lower)) {
                    names.add(online.getName());
                }
            }
            return names;
        }
        if (args.length == 2) {
            return List.of("confirm");
        }
        return List.of();
    }
}
