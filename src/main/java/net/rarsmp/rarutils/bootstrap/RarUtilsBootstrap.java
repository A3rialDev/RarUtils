package net.rarsmp.rarutils.bootstrap;

import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.bootstrap.PluginBootstrap;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.event.RegistryEvents;
import io.papermc.paper.registry.keys.tags.DialogTagKeys;
import net.rarsmp.rarutils.gui.rarsmp.RarsmpDialogFactory;

import java.util.List;

public final class RarUtilsBootstrap implements PluginBootstrap {

    @Override
    public void bootstrap(BootstrapContext context) {
        context.getLifecycleManager().registerEventHandler(
                RegistryEvents.DIALOG.compose().newHandler(event -> event.registry().register(
                        RarsmpDialogFactory.MAIN_MENU_KEY,
                        RarsmpDialogFactory::configureRegistryEntry
                ))
        );

        context.getLifecycleManager().registerEventHandler(
                LifecycleEvents.TAGS.postFlatten(RegistryKey.DIALOG),
                event -> event.registrar().addToTag(
                        DialogTagKeys.PAUSE_SCREEN_ADDITIONS,
                        List.of(RarsmpDialogFactory.MAIN_MENU_KEY)
                )
        );
    }
}
