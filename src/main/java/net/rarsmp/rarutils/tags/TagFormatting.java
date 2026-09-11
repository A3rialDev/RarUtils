package net.rarsmp.rarutils.tags;

import org.bukkit.configuration.ConfigurationSection;

import java.util.List;
import java.util.Locale;

final class TagFormatting {

    private TagFormatting() {
    }

    static String buildDisplay(ConfigurationSection entry, String id) {
        List<String> gradient = entry.getStringList("gradient");
        if (gradient.isEmpty()) {
            gradient = entry.getStringList("colors");
        }
        if (!gradient.isEmpty()) {
            String label = entry.getString("label", plainLabel(id)).toUpperCase(Locale.ROOT);
            String symbol = entry.getString("symbol", "");
            return gradientBold(label, gradient, symbol);
        }
        return uppercaseLegacyDisplay(entry.getString("display", plainLabel(id)));
    }

    static String uppercaseLegacyDisplay(String input) {
        if (input == null || input.isBlank()) {
            return input;
        }
        StringBuilder out = new StringBuilder(input.length());
        int index = 0;
        while (index < input.length()) {
            if (input.startsWith("&#", index) && index + 8 <= input.length()) {
                out.append(input, index, index + 8);
                index += 8;
                continue;
            }
            if (input.charAt(index) == '&' && index + 1 < input.length()) {
                out.append(input, index, index + 2);
                index += 2;
                continue;
            }
            char ch = input.charAt(index);
            out.append(Character.isLetter(ch) ? Character.toUpperCase(ch) : ch);
            index++;
        }
        return out.toString();
    }

    static String gradientBold(String text, List<String> gradient, String symbol) {
        StringBuilder out = new StringBuilder();
        if (symbol != null && !symbol.isBlank()) {
            out.append(gradient.getFirst()).append("&l").append(symbol).append(' ');
        }
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == ' ') {
                out.append(' ');
                continue;
            }
            out.append(gradient.get(i % gradient.size())).append("&l").append(ch);
        }
        return out.toString();
    }

    private static String plainLabel(String id) {
        if (id == null || id.isBlank()) {
            return "TAG";
        }
        return id.replace('_', ' ').toUpperCase(Locale.ROOT);
    }
}
