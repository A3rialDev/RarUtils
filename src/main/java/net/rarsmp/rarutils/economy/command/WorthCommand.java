package net.rarsmp.rarutils.economy.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.economy.SellPriceService;
import net.rarsmp.rarutils.economy.WorthSort;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerCommandAccess;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

public final class WorthCommand implements CommandExecutor {

    private final RarUtils plugin;

    public WorthCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                               @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getEconomyConfig(), "player-only");
            return true;
        }
        if (!PlayerCommandAccess.canUse(player, plugin, "rarutils.worth", label)) {
            MessageUtil.sendFeature(player, plugin.getEconomyConfig(), "no-permission");
            return true;
        }

        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand.getType() != Material.AIR) {
            double price = plugin.getSellPriceService().getPrice(hand.getType());
            if (price <= 0.0) {
                MessageUtil.sendFeature(player, plugin.getEconomyConfig(), "worth-no-price",
                        "{item}", SellPriceService.formatMaterial(hand.getType()));
                return true;
            }
            player.sendMessage(TextUtil.parse(
                    MessageUtil.normalizeChatColors(
                            plugin.getItemWorthService().formatWorthMessage(hand.getType(), price),
                            null)));
            return true;
        }

        plugin.getWorthGuiService().open(player, 0, WorthSort.NAME_A_TO_Z, "");
        return true;
    }
}
