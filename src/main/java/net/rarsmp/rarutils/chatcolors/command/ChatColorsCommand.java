package net.rarsmp.rarutils.chatcolors.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.chatcolors.ChatColorDefinition;
import net.rarsmp.rarutils.chatcolors.PlayerChatColorService;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class ChatColorsCommand implements CommandExecutor {

    private final RarUtils plugin;
    private final boolean openGui;

    public ChatColorsCommand(RarUtils plugin, boolean openGui) {
        this.plugin = plugin;
        this.openGui = openGui;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getChatColorsConfig(), "player-only");
            return true;
        }
        if (openGui) {
            if (plugin.getChatColorsGuiService() != null) {
                plugin.getChatColorsGuiService().open(player);
            }
            return true;
        }
        showEquipped(player);
        return true;
    }

    private void showEquipped(Player player) {
        PlayerChatColorService colors = plugin.getPlayerChatColorService();
        if (colors == null) {
            return;
        }
        ChatColorDefinition selected = colors.getSelected(player.getUniqueId()).orElse(null);
        if (selected == null) {
            MessageUtil.sendFeature(player, plugin.getChatColorsConfig(), "color-none");
            return;
        }
        String display = plugin.getChatColorsGuiService() != null
                ? plugin.getChatColorsGuiService().formatStatusName(selected)
                : selected.displayName();
        MessageUtil.sendFeature(player, plugin.getChatColorsConfig(), "color-status",
                "{color}", display);
    }
}
