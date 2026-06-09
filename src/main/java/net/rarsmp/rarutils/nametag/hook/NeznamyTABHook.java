package net.rarsmp.rarutils.nametag.hook;

import net.rarsmp.rarutils.nametag.NameTagService;
import org.jetbrains.annotations.NotNull;

public final class NeznamyTABHook {

    private NeznamyTABHook() {
    }

    public static void inject(@NotNull NameTagService service) {
        if (service.getPlugin().getServer().getPluginManager().getPlugin("TAB") != null) {
            service.getPlugin().getLogger().info("TAB detected — vanilla nametags remain handled by DisplayNameTags.");
        }
    }
}
