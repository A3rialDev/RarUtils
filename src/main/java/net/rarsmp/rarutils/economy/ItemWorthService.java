package net.rarsmp.rarutils.economy;

import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ItemWorthService {

    private static final String WORTH_MARKER = "worth:";

    private final RarUtils plugin;
    private final SellPriceService sellPriceService;

    public ItemWorthService(RarUtils plugin, SellPriceService sellPriceService) {
        this.plugin = plugin;
        this.sellPriceService = sellPriceService;
    }

    public void applyWorth(ItemStack item) {
        if (item == null || item.getType().isAir() || item.getType() == Material.SPAWNER) {
            return;
        }
        double unitPrice = sellPriceService.getPrice(item.getType());
        if (unitPrice <= 0.0) {
            return;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null || hasWorthLine(meta)) {
            return;
        }
        List<Component> lore = meta.lore() != null ? new ArrayList<>(meta.lore()) : new ArrayList<>();
        lore.add(TextUtil.parseGuiLore(formatWorthLine(unitPrice)));
        meta.lore(lore);
        item.setItemMeta(meta);
    }

    public void applyWorth(ItemStack[] items) {
        if (items == null) {
            return;
        }
        for (ItemStack item : items) {
            applyWorth(item);
        }
    }

    public String formatWorthLine(double unitPrice) {
        FileConfiguration config = plugin.getEconomyConfig();
        String template = config.getString("worth.lore-line", "&#888888Worth: &#2bfb33{price}");
        return template.replace("{price}", plugin.getEconomyService().format(unitPrice));
    }

    public String formatWorthMessage(Material material, double unitPrice) {
        FileConfiguration config = plugin.getEconomyConfig();
        String template = config.getString("worth.hold-message",
                "{prefix} &#AAAAAA{material} &#888888is worth &#2bfb33{price} &#888888each.");
        return template
                .replace("{prefix}", net.rarsmp.rarutils.util.TextUtil.normalizePrefix(
                        config.getString("prefix", "&#2bfb33&lMONEY &#888888▶")))
                .replace("{material}", SellPriceService.formatMaterial(material))
                .replace("{price}", plugin.getEconomyService().format(unitPrice));
    }

    private boolean hasWorthLine(ItemMeta meta) {
        List<Component> lore = meta.lore();
        if (lore == null || lore.isEmpty()) {
            return false;
        }
        for (Component line : lore) {
            String plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                    .serialize(line).toLowerCase(Locale.ROOT);
            if (plain.contains(WORTH_MARKER)) {
                return true;
            }
        }
        return false;
    }
}
