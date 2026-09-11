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

    public static boolean isControlSlot(FileConfiguration config, int slot) {
        if (slot < 0) {
            return false;
        }
        for (String key : List.of("previous-page", "information", "next-page")) {
            ConfigurationSection section = config.getConfigurationSection("gui.controls." + key);
            if (section != null && section.getInt("slot", -1) == slot) {
                return true;
            }
        }
        return false;
    }

    /** Setting icon on top row; dye sits below (default offset 18) and must stay above row 6. */
    public static boolean isValidSettingSlots(FileConfiguration config, int mainSlot, int statusSlot) {
        int offset = config.getInt("gui.status-offset", 18);
        if (mainSlot < 9 || mainSlot > 25 || statusSlot != mainSlot + offset) {
            return false;
        }
        if (statusSlot < 27 || statusSlot > 43) {
            return false;
        }
        return !isControlSlot(config, mainSlot) && !isControlSlot(config, statusSlot);
    }

    public static int defaultStatusOffset(FileConfiguration config) {
        return config.getInt("gui.status-offset", 18);
    }

    public static int statusSlotForSetting(FileConfiguration config, String settingKey, int mainSlot) {
        ConfigurationSection section = config.getConfigurationSection("settings." + settingKey);
        int offset = section != null ? section.getInt("status-offset", defaultStatusOffset(config))
                : defaultStatusOffset(config);
        return mainSlot + offset;
    }

    public static String settingKeyForSlot(FileConfiguration config, int page, int slot) {
        List<String> onPage = settingsOnPage(config, page);
        for (int i = 0; i < onPage.size(); i++) {
            int mainSlot = mainSlotForIndex(config, i);
            if (mainSlot >= 0 && slot == mainSlot) {
                return onPage.get(i);
            }
        }
        return null;
    }

    public static boolean isSettingSlot(FileConfiguration config, int page, int slot) {
        return settingKeyForSlot(config, page, slot) != null;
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
}
