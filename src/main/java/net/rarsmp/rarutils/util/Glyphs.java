package net.rarsmp.rarutils.util;

import java.util.Map;

/**
 * Private-use-area glyphs supplied by the RarSMP resource pack
 * (see {@code resourcepack/assets/minecraft/font/default.json}).
 *
 * <p>Use the placeholders in any config string - lore, message or hologram - and
 * {@link #apply(String)} swaps them for the codepoint. Clients without the pack
 * render these as tofu boxes, so never put one in a message that must stay legible
 * without it.
 */
public final class Glyphs {

    /** left mouse button &mdash; mouse_left.png */
    public static final String MOUSE_LEFT = "\uE001";

    /** right mouse button &mdash; mouse_right.png */
    public static final String MOUSE_RIGHT = "\uE002";

    /** both mouse buttons &mdash; mouse_both.png */
    public static final String MOUSE_BOTH = "\uE003";

    /** shift + click &mdash; mouse_shift.png */
    public static final String MOUSE_SHIFT = "\uE004";

    /** crate key icon &mdash; key.png */
    public static final String KEY = "\uE005";

    /** crate icon &mdash; crate.png */
    public static final String CRATE = "\uE006";

    private static final Map<String, String> PLACEHOLDERS = Map.of(
            "{mouse_left}", MOUSE_LEFT,
            "{mouse_right}", MOUSE_RIGHT,
            "{mouse_both}", MOUSE_BOTH,
            "{mouse_shift}", MOUSE_SHIFT,
            "{icon_key}", KEY,
            "{icon_crate}", CRATE);

    private Glyphs() {
    }

    /** Replaces every {@code {mouse_left}}-style placeholder with its glyph. */
    public static String apply(String input) {
        if (input == null || input.isEmpty() || input.indexOf('{') < 0) {
            return input;
        }
        String out = input;
        for (Map.Entry<String, String> entry : PLACEHOLDERS.entrySet()) {
            if (out.contains(entry.getKey())) {
                out = out.replace(entry.getKey(), entry.getValue());
            }
        }
        return out;
    }
}
