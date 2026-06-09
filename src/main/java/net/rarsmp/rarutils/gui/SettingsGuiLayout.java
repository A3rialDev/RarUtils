package net.rarsmp.rarutils.gui;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class SettingsGuiLayout {

    private SettingsGuiLayout() {
    }

    public static int totalPages(FileConfiguration config) {
        int perPage = settingsPerPage(config);
        int count = config.getStringList("gui.pages").size();
        if (count == 0) {
            return 1;
        }
        return Math.max(1, (count + perPage - 1) / perPage);
    }

    public static int settingsPerPage(FileConfiguration config) {
        List<Integer> slots = config.getIntegerList("gui.settings-slots");
        return Math.max(1, slots.isEmpty() ? 1 : slots.size());
    }

    public static List<String> settingsOnPage(FileConfiguration config, int page) {
        List<String> all = config.getStringList("gui.pages");
        if (all.isEmpty()) {
            return List.of();
        }
        int perPage = settingsPerPage(config);
        int start = page * perPage;
        if (start >= all.size()) {
            return List.of();
        }
        return List.copyOf(all.subList(start, Math.min(start + perPage, all.size())));
    }

    public static int mainSlotForIndex(FileConfiguration config, int indexOnPage) {
        List<Integer> slots = config.getIntegerList("gui.settings-slots");
        if (indexOnPage < 0 || indexOnPage >= slots.size()) {
            return -1;
        }
        return slots.get(indexOnPage);
    }

    public static int statusSlotForSetting(FileConfiguration config, String settingKey, int mainSlot) {
        ConfigurationSection section = config.getConfigurationSection("settings." + settingKey);
        int offset = section != null ? section.getInt("status-offset", 9) : 9;
        return mainSlot + offset;
    }

    public static String settingKeyForSlot(FileConfiguration config, int page, int slot) {
        List<String> onPage = settingsOnPage(config, page);
        for (int i = 0; i < onPage.size(); i++) {
            int mainSlot = mainSlotForIndex(config, i);
            if (mainSlot < 0) {
                continue;
            }
            String key = onPage.get(i);
            if (slot == mainSlot || slot == statusSlotForSetting(config, key, mainSlot)) {
                return key;
            }
        }
        return null;
    }

    public static boolean isStatusSlot(FileConfiguration config, int page, int slot) {
        List<String> onPage = settingsOnPage(config, page);
        for (int i = 0; i < onPage.size(); i++) {
            String key = onPage.get(i);
            int mainSlot = mainSlotForIndex(config, i);
            if (mainSlot >= 0 && slot == statusSlotForSetting(config, key, mainSlot)) {
                return true;
            }
        }
        return false;
    }

    public static List<Integer> interactiveSlots(FileConfiguration config, int page) {
        List<String> onPage = settingsOnPage(config, page);
        if (onPage.isEmpty()) {
            return List.of();
        }
        List<Integer> slots = new ArrayList<>(onPage.size() * 2);
        for (int i = 0; i < onPage.size(); i++) {
            int mainSlot = mainSlotForIndex(config, i);
            if (mainSlot < 0) {
                continue;
            }
            slots.add(mainSlot);
            slots.add(statusSlotForSetting(config, onPage.get(i), mainSlot));
        }
        return Collections.unmodifiableList(slots);
    }
}
