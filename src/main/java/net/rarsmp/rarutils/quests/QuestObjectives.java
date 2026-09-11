package net.rarsmp.rarutils.quests;

import org.bukkit.configuration.file.FileConfiguration;

public final class QuestObjectives {

    private QuestObjectives() {
    }

    public static String formatSubtitle(QuestDefinition quest) {
        return "&7" + formatPlain(quest);
    }

    public static String formatPlain(QuestDefinition quest) {
        return switch (quest.type()) {
            case PLAYTIME -> "Be on the server for " + formatPlaytime(quest.target());
            case KILL -> "Kill " + quest.target() + " "
                    + (quest.entityType() != null
                    ? prettifyEntity(quest.entityType().name())
                    : "mobs");
            case MINING -> "Mine " + quest.target() + " blocks";
            case WALK -> "Walk " + quest.target() + " blocks";
            case VISIT_WORLD -> "Visit " + prettifyWorld(quest.worldName());
        };
    }

    public static String formatPlaytime(int minutes) {
        if (minutes >= 60 && minutes % 60 == 0) {
            int hours = minutes / 60;
            return hours + (hours == 1 ? " hour" : " hours");
        }
        if (minutes >= 60) {
            int hours = minutes / 60;
            int remaining = minutes % 60;
            return hours + (hours == 1 ? " hour" : " hours") + " " + remaining + " minutes";
        }
        return minutes + (minutes == 1 ? " minute" : " minutes");
    }

    private static String prettifyEntity(String raw) {
        return raw.toLowerCase().replace('_', ' ');
    }

    private static String prettifyWorld(String world) {
        if (world == null || world.isBlank()) {
            return "another world";
        }
        return switch (world.toLowerCase()) {
            case "world_nether" -> "the Nether";
            case "world_the_end" -> "the End";
            default -> world;
        };
    }

    public static java.util.List<Integer> categoryContentSlots(FileConfiguration config) {
        java.util.List<Integer> slots = config.getIntegerList("gui.category.full-slots");
        if (!slots.isEmpty()) {
            return slots;
        }
        int closeSlot = config.getInt("gui.category.close-slot", 49);
        java.util.List<Integer> out = new java.util.ArrayList<>();
        for (int slot = 9; slot <= 53; slot++) {
            if (slot == closeSlot) {
                continue;
            }
            out.add(slot);
        }
        return out;
    }
}
