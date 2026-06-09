package net.rarsmp.rarutils.nametag.hook;

import net.rarsmp.rarutils.nametag.NameTagService;
import org.jetbrains.annotations.NotNull;

public final class SkinRestorerHook {

    private SkinRestorerHook() {
    }

    public static void inject(@NotNull NameTagService service) {
        if (service.getPlugin().getServer().getPluginManager().getPlugin("SkinsRestorer") != null) {
            service.getPlugin().getLogger().info("SkinsRestorer detected — nametag refresh uses player profile updates.");
        }
    }
}
