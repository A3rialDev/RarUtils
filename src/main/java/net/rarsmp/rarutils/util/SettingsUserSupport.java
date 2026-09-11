package net.rarsmp.rarutils.util;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Optional;
import java.util.UUID;

public final class SettingsUserSupport {

    public record EditTarget(Player editor, UUID targetId, String targetName, boolean editingOther) {
    }

    private SettingsUserSupport() {
    }

    public static EditTarget self(Player editor) {
        return new EditTarget(editor, editor.getUniqueId(), editor.getName(), false);
    }

    public static Optional<EditTarget> resolve(Player editor, String[] args, String othersPermission) {
        if (args.length >= 2 && "user".equalsIgnoreCase(args[0])) {
            if (!editor.hasPermission(othersPermission)) {
                return Optional.empty();
            }
            Player target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                editor.sendMessage(TextUtil.parse("&cPlayer not found or offline."));
                return Optional.empty();
            }
            return Optional.of(new EditTarget(editor, target.getUniqueId(), target.getName(), true));
        }
        return Optional.of(self(editor));
    }
}
