package net.rarsmp.rargate.gate;

import com.velocitypowered.api.command.CommandSource;
import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.proxy.ConsoleCommandSource;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/**
 * /unban <player> — removes an active RarGate ban network-wide.
 * Usable in-game from any backend server (proxy command) or the proxy console.
 */
public final class UnbanCommand implements SimpleCommand {

    private static final TextColor ORANGE = TextColor.color(0xFF8C42);
    private static final TextColor RED = TextColor.color(0xFF5555);
    private static final TextColor GREEN = TextColor.color(0x54D941);

    private final ProxyServer server;
    private final ClientGateService gateService;

    public UnbanCommand(ProxyServer server, ClientGateService gateService) {
        this.server = server;
        this.gateService = gateService;
    }

    @Override
    public boolean hasPermission(Invocation invocation) {
        return invocation.source() instanceof ConsoleCommandSource
                || invocation.source().hasPermission("rargate.unban");
    }

    @Override
    public List<String> suggest(Invocation invocation) {
        return List.of();
    }

    @Override
    public void execute(Invocation invocation) {
        CommandSource source = invocation.source();
        String[] args = invocation.arguments();
        if (args.length != 1 || args[0].isBlank()) {
            source.sendMessage(Component.text("Usage: /unban <player>", ORANGE));
            return;
        }
        String name = args[0].trim();
        // 1) stored ban by name (case-insensitive) or ban id, 2) online player, 3) offline UUID as typed
        UUID uuid = gateService.findBan(name)
                .or(() -> server.getPlayer(name).map(Player::getUniqueId))
                .orElseGet(() -> UUID.nameUUIDFromBytes(
                        ("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8)));
        if (gateService.unbanPlayer(uuid)) {
            source.sendMessage(Component.text("Unbanned " + name + " — they can join again.", GREEN));
            return;
        }
        // no RarGate ban: hand the command through to the backend server (RarUtils /unban)
        if (source instanceof Player player && player.getCurrentServer().isPresent()) {
            player.spoofChatInput("/unban " + name);
            return;
        }
        source.sendMessage(Component.text("No active RarGate ban found for " + name + ".", RED));
    }
}
