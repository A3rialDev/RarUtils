package net.rarsmp.rarutils.chatcolors;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.rarsmp.rarutils.util.TextUtil;

import java.util.ArrayList;
import java.util.List;

public final class ChatColorRenderer {

    private static final int[] RAINBOW = {
            0xFF5555, 0xFF8800, 0xFFFF55, 0x55FF55, 0x55AAFF, 0xAA55FF, 0xFF55FF
    };

    private ChatColorRenderer() {
    }

    public static Component colorizeMessage(Component message, ChatColorDefinition definition) {
        if (definition == null) {
            return message;
        }
        return switch (definition.type()) {
            case SOLID -> applySolid(message, definition.color());
            case BOLD -> {
                Component colored = applySolid(message, definition.color());
                yield colored.style(colored.style().decorate(net.kyori.adventure.text.format.TextDecoration.BOLD));
            }
            case GRADIENT -> applyGradient(message, definition.gradient());
            case RAINBOW -> applyRainbow(message);
        };
    }

    public static Component applySolid(Component message, String legacyColor) {
        TextColor color = TextUtil.parse(legacyColor).style().color();
        if (color == null) {
            return message;
        }
        return message.style(message.style().color(color));
    }

    public static Component applyGradient(Component message, List<String> gradientHex) {
        if (gradientHex == null || gradientHex.isEmpty()) {
            return message;
        }
        String plain = PlainTextComponentSerializer.plainText().serialize(message);
        if (plain.isEmpty()) {
            return message;
        }
        List<TextColor> colors = new ArrayList<>(gradientHex.size());
        for (String hex : gradientHex) {
            TextColor color = TextUtil.parse(hex).style().color();
            if (color != null) {
                colors.add(color);
            }
        }
        if (colors.isEmpty()) {
            return message;
        }
        TextComponent.Builder builder = Component.text();
        for (int i = 0; i < plain.length(); i++) {
            TextColor color = colors.get(i % colors.size());
            builder.append(Component.text(plain.charAt(i)).color(color));
        }
        return builder.build();
    }

    public static Component applyRainbow(Component message) {
        String plain = PlainTextComponentSerializer.plainText().serialize(message);
        if (plain.isEmpty()) {
            return message;
        }
        TextComponent.Builder builder = Component.text();
        for (int i = 0; i < plain.length(); i++) {
            int rgb = RAINBOW[i % RAINBOW.length];
            builder.append(Component.text(plain.charAt(i)).color(TextColor.color(rgb)));
        }
        return builder.build();
    }
}
