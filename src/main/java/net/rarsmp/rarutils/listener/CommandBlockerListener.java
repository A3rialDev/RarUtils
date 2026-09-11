package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.crossserver.ServerAccess;
import net.rarsmp.rarutils.service.CommandBlockerService;
import net.rarsmp.rarutils.util.Debug;
import net.rarsmp.rarutils.util.MessageDelivery;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.command.UnknownCommandEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerCommandSendEvent;

import java.util.ArrayList;
import java.util.List;

public final class CommandBlockerListener implements Listener {

    private final RarUtils plugin;

    public CommandBlockerListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onUnknownCommand(UnknownCommandEvent event) {
        CommandBlockerService service = plugin.getCommandBlockerService();
        if (!service.isUnknownCommandEnabled()) {
            return;
        }
        if (!(event.getSender() instanceof Player player)) {
            return;
        }
        if (service.canBypass(player)) {
            return;
        }

        ConfigurationSection section = service.getConfig().getConfigurationSection("unknown-command");
        if (section == null) {
            return;
        }

        Debug.command(plugin, player, "Unknown command feedback for " + player.getName());

        plugin.getCommandBlockerService().sendUnknownCommandFeedback(player);
        event.message(null);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onCommandPreprocess(PlayerCommandPreprocessEvent event) {
        CommandBlockerService service = plugin.getCommandBlockerService();
        if (!service.isBlockerEnabled()) {
            return;
        }

        Player player = event.getPlayer();
        if (service.canBypass(player)) {
            return;
        }

        String base = service.baseCommand(event.getMessage());
        if (service.isUnknownCommand(base)) {
            return;
        }

        if (service.isAllowed(player, event.getMessage())) {
            Debug.command(plugin, player, "Allowed /" + base + " for " + player.getName());
            return;
        }

        if (ServerAccess.isPrivilegedServerCommand(base)) {
            event.setCancelled(true);
            service.sendUnknownCommandFeedback(player);
            return;
        }

        event.setCancelled(true);
        Debug.command(plugin, player, "Blocked /" + base + " for " + player.getName());
        ConfigurationSection section = service.getConfig().getConfigurationSection("command-blocker");
        if (section == null) {
            return;
        }

        sendBlockerStyleFeedback(player, section);
    }

    private void sendBlockerStyleFeedback(Player player, ConfigurationSection section) {
        String prefix = section.getString("prefix", "&#FF0000&lERROR &#888888▶");
        String body = section.getString("message", "{prefix} &cYou cannot use this command");
        MessageDelivery delivery = MessageDelivery.fromConfig(section.getString("delivery", "BOTH"));
        MessageUtil.sendPrefixed(player, prefix, body, delivery);
        SoundUtil.play(player, section, "sound");
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onCommandSend(PlayerCommandSendEvent event) {
        CommandBlockerService service = plugin.getCommandBlockerService();
        if (!service.isBlockerEnabled()) {
            return;
        }

        Player player = event.getPlayer();
        if (service.canBypass(player)) {
            return;
        }

        CommandBlockerService.AllowedCommands allowed = service.resolveAllowed(player);
        if (allowed.allowAll()) {
            return;
        }

        List<String> toRemove = new ArrayList<>();
        for (String command : event.getCommands()) {
            // Namespaced variants (rarutils:store, minecraft:msg, ...) never show — only the
            // plain alias is suggested.
            if (command.indexOf(':') >= 0) {
                toRemove.add(command);
                continue;
            }
            String display = service.displayCommand(command);
            if (ServerAccess.shouldHideFromTab(player, display)) {
                toRemove.add(command);
                continue;
            }
            if (!allowed.commands().contains(display)) {
                toRemove.add(command);
            }
        }
        event.getCommands().removeAll(toRemove);
    }
}
