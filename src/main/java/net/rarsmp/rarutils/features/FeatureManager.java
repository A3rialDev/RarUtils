package net.rarsmp.rarutils.features;

import net.rarsmp.rarutils.RarUtils;

public final class FeatureManager {

    private final RarUtils plugin;

    public FeatureManager(RarUtils plugin) {
        this.plugin = plugin;
    }

    public boolean isEnabled(String feature) {
        return plugin.getConfig().getBoolean("features." + feature, true);
    }
}
