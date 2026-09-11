package net.rarsmp.rarutils.duel;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.GuiCloseItems;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class DuelReplayPlaybackService {

    private final RarUtils plugin;
    private final Map<UUID, PlaybackSession> sessions = new ConcurrentHashMap<>();

    public DuelReplayPlaybackService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void open(Player viewer, String replayId) {
        DuelReplayRecorder recorder = plugin.getDuelReplayRecorder();
        if (recorder == null) {
            return;
        }
        Optional<DuelReplayRecorder.StoredReplay> replayOpt = recorder.load(replayId);
        if (replayOpt.isEmpty()) {
            MessageUtil.sendFeature(viewer, plugin.getDuelConfig(), "replay-not-found", "{id}", replayId);
            return;
        }
        stop(viewer);
        PlaybackSession session = new PlaybackSession(viewer.getUniqueId(), replayOpt.get(), 0, false, null);
        sessions.put(viewer.getUniqueId(), session);
        viewer.setGameMode(GameMode.SPECTATOR);
        openControls(viewer, session);
        applyFrame(viewer, session);
    }

    public void stop(Player viewer) {
        PlaybackSession session = sessions.remove(viewer.getUniqueId());
        if (session != null && session.task() != null) {
            session.task().cancel();
        }
        if (viewer.getGameMode() == GameMode.SPECTATOR) {
            viewer.setGameMode(GameMode.SURVIVAL);
        }
    }

    public boolean handleClick(Player viewer, int slot) {
        PlaybackSession session = sessions.get(viewer.getUniqueId());
        if (session == null) {
            return false;
        }
        return switch (slot) {
            case 2 -> {
                session.paused(true);
                if (session.task() != null) {
                    session.task().cancel();
                }
                yield true;
            }
            case 4 -> {
                if (session.paused()) {
                    session.paused(false);
                    startAuto(session);
                }
                yield true;
            }
            case 6 -> {
                stop(viewer);
                viewer.closeInventory();
                yield true;
            }
            case 8 -> {
                session.povPlayerOne(!session.povPlayerOne());
                applyFrame(viewer, session);
                yield true;
            }
            case 13 -> {
                session.povPlayerOne(true);
                applyFrame(viewer, session);
                yield true;
            }
            case 15 -> {
                session.povPlayerOne(false);
                applyFrame(viewer, session);
                yield true;
            }
            default -> false;
        };
    }

    private void openControls(Player viewer, PlaybackSession session) {
        var holder = new DuelReplayHolder(session.replay().id());
        var inventory = Bukkit.createInventory(holder, 27,
                TextUtil.parseGuiTitle("&8Replay " + session.replay().id()));
        holder.bind(inventory);
        inventory.setItem(2, controlItem(Material.RED_DYE, "&#FF5555&lPause", List.of(
                "&8Replay", "&7", "&#FF5555Pause playback")));
        inventory.setItem(4, controlItem(Material.LIME_DYE, "&#55FF55&lPlay", List.of(
                "&8Replay", "&7", "&#55FF55Continue playback")));
        inventory.setItem(6, GuiCloseItems.build(plugin));
        inventory.setItem(8, controlItem(Material.ENDER_EYE, "&#55AAFF&lSpectate POV", List.of(
                "&8Replay", "&7", "&#FFFFFFSwitch camera view")));
        inventory.setItem(13, playerHead(session.replay().playerOneName(), "&#55FF55" + session.replay().playerOneName()));
        inventory.setItem(15, playerHead(session.replay().playerTwoName(), "&#FF5555" + session.replay().playerTwoName()));
        inventory.setItem(22, infoItem(session.replay()));
        viewer.openInventory(inventory);
        startAuto(session);
    }

    private void startAuto(PlaybackSession session) {
        if (session.task() != null) {
            session.task().cancel();
        }
        Player viewer = Bukkit.getPlayer(session.viewerId());
        if (viewer == null) {
            return;
        }
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (session.paused()) {
                return;
            }
            int next = session.frameIndex() + 1;
            if (next >= session.replay().frames().size()) {
                session.paused(true);
                if (session.task() != null) {
                    session.task().cancel();
                }
                return;
            }
            session.frameIndex(next);
            applyFrame(viewer, session);
        }, 2L, 2L);
        session.task(task);
    }

    private void applyFrame(Player viewer, PlaybackSession session) {
        if (session.replay().frames().isEmpty()) {
            return;
        }
        int index = Math.max(0, Math.min(session.frameIndex(), session.replay().frames().size() - 1));
        DuelReplayFrame frame = session.replay().frames().get(index);
        DuelReplayRecorder recorder = plugin.getDuelReplayRecorder();
        if (recorder == null) {
            return;
        }
        var loc = recorder.frameLocation(session.replay(), frame, session.povPlayerOne());
        if (loc != null) {
            viewer.teleport(loc);
        }
        String povName = session.povPlayerOne() ? session.replay().playerOneName() : session.replay().playerTwoName();
        viewer.sendActionBar(TextUtil.parse("&#55AAFFViewing &#FFFFFF" + povName
                + " &#AAAAAA| &#FFFFFFFrame " + (index + 1) + "/" + session.replay().frames().size()));
    }

    private ItemStack controlItem(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(name));
            meta.lore(TextUtil.parseGuiLoreList(lore));
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack playerHead(String name, String display) {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) item.getItemMeta();
        if (meta != null) {
            meta.setOwner(name);
            meta.displayName(TextUtil.parseGuiItemName(display));
            meta.lore(TextUtil.parseGuiLoreList(List.of(
                    "&8Replay", "&7", "&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to view POV")));
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack infoItem(DuelReplayRecorder.StoredReplay replay) {
        ItemStack item = new ItemStack(Material.BOOK);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName("&#55AAFF&lMatch Info"));
            meta.lore(TextUtil.parseGuiLoreList(List.of(
                    "&8Replay",
                    "&7",
                    "&#FFFF00Information:",
                    "&fArena: &#55AAFF" + replay.arenaName(),
                    "&fFighter: &#55FF55" + replay.playerOneName(),
                    "&fFighter: &#FF5555" + replay.playerTwoName(),
                    "&fFrames: &#FFFFFF" + replay.frames().size(),
                    "&7",
                    "&#AAAAAAUse controls to play back")));
            item.setItemMeta(meta);
        }
        return item;
    }

    private static final class PlaybackSession {
        private final UUID viewerId;
        private final DuelReplayRecorder.StoredReplay replay;
        private int frameIndex;
        private boolean paused;
        private boolean povPlayerOne;
        private BukkitTask task;

        private PlaybackSession(UUID viewerId, DuelReplayRecorder.StoredReplay replay,
                                int frameIndex, boolean paused, BukkitTask task) {
            this.viewerId = viewerId;
            this.replay = replay;
            this.frameIndex = frameIndex;
            this.paused = paused;
            this.povPlayerOne = true;
            this.task = task;
        }

        private UUID viewerId() {
            return viewerId;
        }

        private DuelReplayRecorder.StoredReplay replay() {
            return replay;
        }

        private int frameIndex() {
            return frameIndex;
        }

        private void frameIndex(int frameIndex) {
            this.frameIndex = frameIndex;
        }

        private boolean paused() {
            return paused;
        }

        private void paused(boolean paused) {
            this.paused = paused;
        }

        private boolean povPlayerOne() {
            return povPlayerOne;
        }

        private void povPlayerOne(boolean povPlayerOne) {
            this.povPlayerOne = povPlayerOne;
        }

        private BukkitTask task() {
            return task;
        }

        private void task(BukkitTask task) {
            this.task = task;
        }
    }
}
