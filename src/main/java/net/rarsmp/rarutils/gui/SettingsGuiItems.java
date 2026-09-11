package net.rarsmp.rarutils.gui;

import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class SettingsGuiItems {

    private static final String ENABLED_COLOR = TextUtil.GUI_CONFIRM_COLOR;
    private static final String DISABLED_COLOR = "&#888888";

    private SettingsGuiItems() {
    }

    public static ItemStack buildToggleSettingItem(ConfigurationSection settingSection, boolean enabled) {
        if (settingSection == null) {
            return new ItemStack(Material.PAPER);
        }
        ConfigurationSection state = settingSection.getConfigurationSection(enabled ? "enabled" : "disabled");
        if (state == null) {
            state = settingSection.getConfigurationSection("enabled");
        }
        if (state == null) {
            return new ItemStack(Material.PAPER);
        }
        List<String> lore = normalizeStateLore(new ArrayList<>(state.getStringList("lore")), state.getString("name", ""), enabled);
        lore.add("&7");
        lore.add(enabled
                ? "&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to disable"
                : "&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to enable");
        return buildItem(
                state.getString("material", "PAPER"),
                state.getString("name", ""),
                lore);
    }

    public static ItemStack buildStatusDye(boolean enabled) {
        Material material = enabled ? Material.LIME_DYE : Material.RED_DYE;
        String stateColor = enabled ? ENABLED_COLOR : DISABLED_COLOR;
        String stateLabel = enabled ? "ON" : "OFF";
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.displayName(TextUtil.parseGuiItemName(stateColor + "&l" + stateLabel));
        meta.lore(TextUtil.parseGuiLoreList(List.of(
                "&fState: " + stateColor + stateLabel
        )));
        stack.setItemMeta(meta);
        return stack;
    }

    public static ItemStack buildDescriptionItem(ConfigurationSection section) {
        if (section == null) {
            return new ItemStack(Material.PAPER);
        }
        return buildItem(
                section.getString("material", "PAPER"),
                section.getString("name", ""),
                filterDescriptionLore(section.getStringList("lore")));
    }

    public static String featureLabel(ConfigurationSection settingSection, boolean enabled) {
        if (settingSection == null) {
            return "Setting";
        }
        ConfigurationSection state = settingSection.getConfigurationSection(enabled ? "enabled" : "disabled");
        if (state == null) {
            state = settingSection.getConfigurationSection("enabled");
        }
        if (state == null) {
            return "Setting";
        }
        String raw = state.getString("name", "Setting");
        return TextUtil.stripLegacyColors(raw);
    }

    public static String toggleChatMessage(boolean enabled, String featureLabel) {
        String stateColor = enabled ? ENABLED_COLOR : DISABLED_COLOR;
        String stateWord = enabled ? "ON" : "OFF";
        String feature = featureLabel == null || featureLabel.isBlank() ? "Setting" : featureLabel;
        return "&#FFFFFF" + feature + " &#FFFFFFis now " + stateColor + stateWord;
    }

    private static List<String> normalizeStateLore(List<String> lore, String displayName, boolean enabled) {
        if (lore == null || lore.isEmpty()) {
            return List.of();
        }
        String accent = firstHexColor(displayName);
        List<String> normalized = new ArrayList<>(lore.size());
        for (String line : lore) {
            if (line == null) {
                continue;
            }
            String out = line
                    .replace("Status: &#55FF55Enabled", "Status: " + ENABLED_COLOR + "ON")
                    .replace("Status: &#55FF55Active", "Status: " + ENABLED_COLOR + "ON")
                    .replace("Status: &#FF5555Disabled", "Status: " + DISABLED_COLOR + "OFF")
                    .replace("Status: &#FF5555Inactive", "Status: " + DISABLED_COLOR + "OFF")
                    .replace("Setting is enabled", "Setting is ON")
                    .replace("Setting is disabled", "Setting is OFF");
            if (accent != null && out.contains("Information:")) {
                out = out.replace("&#FFFF00Information:", accent + "Information:")
                        .replace("&#55FF55Information:", accent + "Information:")
                        .replace("&#888888Information:", accent + "Information:");
            }
            normalized.add(out);
        }
        return normalized;
    }

    private static String firstHexColor(String text) {
        if (text == null) {
            return null;
        }
        int idx = text.indexOf("&#");
        if (idx < 0 || idx + 8 > text.length()) {
            return null;
        }
        String candidate = text.substring(idx, idx + 8);
        if (!candidate.matches("(?i)&#[0-9a-f]{6}")) {
            return null;
        }
        return candidate;
    }

    private static List<String> filterDescriptionLore(List<String> loreLines) {
        if (loreLines == null || loreLines.isEmpty()) {
            return List.of();
        }
        List<String> filtered = new ArrayList<>();
        for (String line : loreLines) {
            String plain = TextUtil.stripLegacyColors(line).toLowerCase(Locale.ROOT);
            if (plain.contains("status:") || plain.contains("click") && plain.contains("dye")) {
                continue;
            }
            filtered.add(line);
        }
        return filtered;
    }

    private static ItemStack buildItem(String materialName, String name, List<String> loreLines) {
        Material material = Material.matchMaterial(materialName == null ? "PAPER" : materialName);
        if (material == null) {
            material = Material.PAPER;
        }
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.displayName(TextUtil.parseGuiItemName(name == null ? "" : name));
        if (loreLines != null && !loreLines.isEmpty()) {
            meta.lore(TextUtil.parseGuiLoreList(loreLines));
        }
        stack.setItemMeta(meta);
        return stack;
    }
}
