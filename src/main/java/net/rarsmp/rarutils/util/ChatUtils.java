package net.rarsmp.rarutils.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import java.util.List;

public final class ChatUtils {

    private static final String GENERIC_ERROR_PREFIX = "&#E22F2F&lERROR &#888888▶ &r";
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();

    private ChatUtils() {
    }

    public static Component colorize(String text) {
        return TextUtil.parse(text);
    }

    /** GUI item display names — visible text is uppercased (e.g. Home 1 → HOME 1). */
    public static Component colorizeGuiItemName(String text) {
        return TextUtil.parseGuiItemName(text);
    }

    public static Component colorizeActionBar(String text) {
        return TextUtil.parse(text);
    }

    public static List<Component> colorizeList(List<String> lines) {
        return TextUtil.parseList(lines);
    }

    public static String colorizeRaw(String text) {
        return LEGACY.serialize(TextUtil.parse(text));
    }

    public static Component permissionDenied() {
        return TextUtil.parse(GENERIC_ERROR_PREFIX + "&#E22F2FYou lack permission.");
    }
}
