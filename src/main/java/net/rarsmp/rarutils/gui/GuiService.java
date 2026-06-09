package net.rarsmp.rarutils.gui;

import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.profile.PlayerProfile;

import java.net.MalformedURLException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

public final class GuiService {

    private final RarUtils plugin;

    public GuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void openMedia(Player player) {
        openItemGui(player, plugin.getLinksConfig(), "media-gui", GuiHolder.MEDIA);
    }

    public void openRules(Player player) {
        openItemGui(player, plugin.getRulesConfig(), "rules-gui", GuiHolder.RULES);
    }

    public void openStore(Player player) {
        openItemGui(player, plugin.getLinksConfig(), "store-gui", GuiHolder.STORE);
    }

    public void openLinks(Player player) {
        openItemGui(player, plugin.getLinksConfig(), "links-gui", GuiHolder.LINKS);
    }

    public void openRanks(Player player) {
        openItemGui(player, plugin.getLinksConfig(), "ranks-gui", GuiHolder.RANKS);
    }

    private void openItemGui(Player player, FileConfiguration config, String path, GuiHolder holder) {
        int size = config.getInt(path + ".size", 27);
        Component title = TextUtil.parse(config.getString(path + ".title", "&8Menu"));
        Inventory inventory = Bukkit.createInventory(holder, size, title);

        applyBlackFillers(inventory);

        ConfigurationSection items = config.getConfigurationSection(path + ".items");
        if (items != null) {
            for (String key : items.getKeys(false)) {
                ConfigurationSection itemSection = items.getConfigurationSection(key);
                if (itemSection == null) {
                    continue;
                }
                int slot = itemSection.getInt("slot", -1);
                if (slot >= 0 && slot < size) {
                    inventory.setItem(slot, buildItem(itemSection));
                }
            }
        }

        player.openInventory(inventory);
    }

    private void applyBlackFillers(Inventory inventory) {
        ItemStack filler = pane(Material.BLACK_STAINED_GLASS_PANE);
        for (int i = 0; i < inventory.getSize(); i++) {
            inventory.setItem(i, filler);
        }
    }

    private ItemStack pane(Material material) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(" "));
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack buildItem(ConfigurationSection section) {
        Material material = Material.matchMaterial(section.getString("material", "STONE"));
        if (material == null) {
            material = Material.STONE;
        }
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.displayName(TextUtil.parseGuiItemName(section.getString("name", "")));
        List<String> loreLines = section.getStringList("lore");
        if (!loreLines.isEmpty()) {
            List<Component> lore = new ArrayList<>(loreLines.size());
            for (String line : loreLines) {
                lore.add(TextUtil.parseGuiLore(line));
            }
            meta.lore(lore);
        }
        if (material == Material.PLAYER_HEAD && meta instanceof SkullMeta skullMeta) {
            applySkullTexture(skullMeta, section.getString("texture"));
        }
        stack.setItemMeta(meta);
        return stack;
    }

    private void applySkullTexture(SkullMeta skullMeta, String texture) {
        if (texture == null || texture.isBlank()) {
            return;
        }
        try {
            String decoded = new String(Base64.getDecoder().decode(texture), StandardCharsets.UTF_8);
            int urlStart = decoded.indexOf("http");
            if (urlStart < 0) {
                return;
            }
            int urlEnd = decoded.indexOf('"', urlStart);
            if (urlEnd < 0) {
                return;
            }
            UUID uuid = UUID.nameUUIDFromBytes(texture.getBytes(StandardCharsets.UTF_8));
            PlayerProfile profile = Bukkit.createPlayerProfile(uuid);
            profile.getTextures().setSkin(new URL(decoded.substring(urlStart, urlEnd)));
            skullMeta.setOwnerProfile(profile);
        } catch (IllegalArgumentException | MalformedURLException ignored) {
        }
    }
}
