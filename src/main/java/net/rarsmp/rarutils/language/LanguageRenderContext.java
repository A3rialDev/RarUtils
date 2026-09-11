package net.rarsmp.rarutils.language;

import org.bukkit.entity.Player;

import java.util.ArrayDeque;
import java.util.Deque;

/** Thread-local viewer for localized GUI text while inventories are built. */
public final class LanguageRenderContext {

    private static final Deque<Player> VIEWERS = new ArrayDeque<>();
    private static final ThreadLocal<Player> TRACKED = new ThreadLocal<>();

    private LanguageRenderContext() {
    }

    public static void track(Player player) {
        if (player != null) {
            TRACKED.set(player);
        }
    }

    public static void clearTracked() {
        TRACKED.remove();
    }

    public static void clearIfTracked(Player player) {
        if (player == null) {
            return;
        }
        Player tracked = TRACKED.get();
        if (tracked != null && tracked.getUniqueId().equals(player.getUniqueId())) {
            clearTracked();
        }
    }

    public static void withViewer(Player player, Runnable action) {
        if (player == null || action == null) {
            if (action != null) {
                action.run();
            }
            return;
        }
        track(player);
        VIEWERS.push(player);
        try {
            action.run();
        } finally {
            VIEWERS.pop();
            if (VIEWERS.isEmpty()) {
                clearTracked();
            }
        }
    }

    public static Player viewer() {
        Player stacked = VIEWERS.peek();
        if (stacked != null) {
            return stacked;
        }
        return TRACKED.get();
    }
}
