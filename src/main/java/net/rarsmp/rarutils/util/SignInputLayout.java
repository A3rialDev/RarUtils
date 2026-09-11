package net.rarsmp.rarutils.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.block.sign.SignSide;

public final class SignInputLayout {

    public static final String ARROWS = "↑↑↑↑↑↑↑↑↑↑↑↑↑";
    public static final String PROMPT = "Type here";

    private SignInputLayout() {}

    public static void apply(SignSide side, String currentQuery) {
        side.line(0, Component.empty());
        side.line(1, Component.text(ARROWS, NamedTextColor.GRAY));
        side.line(2, Component.text(PROMPT, NamedTextColor.GRAY));
        side.line(3, Component.empty());
        if (currentQuery != null && !currentQuery.isBlank()) {
            side.line(0, Component.text(currentQuery, NamedTextColor.WHITE));
        }
    }

    public static boolean isMetaLine(String text) {
        if (text == null || text.isBlank()) {
            return true;
        }
        String trimmed = text.trim();
        return PROMPT.equalsIgnoreCase(trimmed)
                || "Type here".equalsIgnoreCase(trimmed)
                || ARROWS.equals(trimmed)
                || "Search".equalsIgnoreCase(trimmed)
                || "Type command".equalsIgnoreCase(trimmed);
    }
}
