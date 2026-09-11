package net.rarsmp.rarutils.goliath.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.duel.DuelReplayRecorder;
import net.rarsmp.rarutils.goliath.DuelReplay;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class MatchReplayCommand implements CommandExecutor, TabCompleter {

    private static final SimpleDateFormat WHEN = new SimpleDateFormat("yyyy-MM-dd HH:mm");

    private final RarUtils plugin;

    public MatchReplayCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            if (plugin.getDuelConfig() != null) {
                MessageUtil.sendFeature(sender, plugin.getDuelConfig(), "replay-usage");
            } else {
                MessageUtil.sendUsage(sender, plugin.getGoliathConfig(), "usage");
            }
            return true;
        }

        String id = DuelReplayRecorder.normalizeId(args[0]);

        DuelReplayRecorder recorder = plugin.getDuelReplayRecorder();
        if (recorder != null && recorder.load(id).isPresent()) {
            if (!(sender instanceof Player player)) {
                MessageUtil.sendFeature(sender, plugin.getDuelConfig(), "player-only");
                return true;
            }
            if (plugin.getDuelReplayPlaybackService() != null) {
                plugin.getDuelReplayPlaybackService().open(player, id);
            }
            return true;
        }

        String goliathId = args[0].toUpperCase(Locale.ROOT);
        if (!goliathId.startsWith("R-")) {
            goliathId = "R-" + goliathId;
        }
        if (plugin.getGoliathService() == null) {
            MessageUtil.sendFeature(sender, plugin.getDuelConfig(), "replay-not-found", "{id}", id);
            return true;
        }
        Optional<DuelReplay> replayOpt = plugin.getGoliathService().findReplay(goliathId);
        if (replayOpt.isEmpty()) {
            MessageUtil.sendFeature(sender, plugin.getDuelConfig(), "replay-not-found", "{id}", id);
            return true;
        }
        DuelReplay replay = replayOpt.get();
        MessageUtil.sendFeature(sender, plugin.getGoliathConfig(), "replay-header", "{id}", replay.id());
        sendLine(sender, "Winner", replay.winnerName());
        sendLine(sender, "Loser", replay.loserName());
        sendLine(sender, "Wager", replay.wager() > 0 ? String.valueOf(replay.wager()) : "None");
        sendLine(sender, "Forfeit", replay.forfeit() ? "Yes" : "No");
        sendLine(sender, "When", WHEN.format(new Date(replay.finishedAt())));
        return true;
    }

    private void sendLine(CommandSender sender, String label, String value) {
        String body = plugin.getGoliathConfig().getString("messages.replay-line.message", "")
                .replace("{label}", label)
                .replace("{value}", value);
        sender.sendMessage(TextUtil.parse(body));
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        return Collections.emptyList();
    }
}
