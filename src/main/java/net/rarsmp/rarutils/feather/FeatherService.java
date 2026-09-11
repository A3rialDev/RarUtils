package net.rarsmp.rarutils.feather;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.ConfigLoader;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.logging.Level;

/**
 * Feather client integration via reflection — compileOnly API is not on our classpath at runtime.
 */
public final class FeatherService {

    private static final String FACTORY_CLASS =
            "net.digitalingot.feather.serverapi.api.meta.ServerListBackgroundFactory";

    private final RarUtils plugin;
    private FileConfiguration config;
    private boolean backgroundApplied;

    public FeatherService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public boolean enable() {
        reload();
        return config.getBoolean("enabled", true)
                && config.getBoolean("server-list-background.enabled", true);
    }

    public boolean isBackgroundApplied() {
        return backgroundApplied;
    }

    public void reload() {
        backgroundApplied = false;
        config = ConfigLoader.load(plugin, "utils/player/feather.yml");
        if (!config.getBoolean("enabled", true)) {
            return;
        }
        applyServerListBackground();
    }

    private void applyServerListBackground() {
        if (!config.getBoolean("server-list-background.enabled", true)) {
            return;
        }
        String fileName = config.getString("server-list-background.file", "backgrounds/server-background.png");
        String sourceName = config.getString("server-list-background.source-file", "");
        File sourceFile = resolveSourceFile(fileName, sourceName);
        if (!sourceFile.exists()) {
            try {
                plugin.saveResource(fileName, false);
            } catch (IllegalArgumentException ignored) {
            }
        }
        if (!sourceFile.exists()) {
            plugin.getLogger().warning("Feather server list background not found: " + sourceFile.getPath());
            return;
        }
        double scaleMultiplier = config.getDouble("server-list-background.scale-multiplier", 1.0);
        double brightness = config.getDouble("server-list-background.brightness", 0.90);
        File processedFile = new File(plugin.getDataFolder(), "backgrounds/.processed/server-background.png");
        try {
            ServerListBackgroundProcessor.Options options =
                    new ServerListBackgroundProcessor.Options(scaleMultiplier, brightness);
            ServerListBackgroundProcessor.process(
                    sourceFile.toPath(),
                    processedFile.toPath(),
                    options);
        } catch (Exception ex) {
            plugin.getLogger().log(Level.WARNING, "Could not process Feather server list background", ex);
            return;
        }
        try {
            ClassLoader loader = featherClassLoader();
            if (loader == null) {
                return;
            }
            Object meta = invokeStatic(loader, "getMetaService");
            Object backgroundFactory = invoke(meta, "getServerListBackgroundFactory");
            Class<?> factoryClass = Class.forName(FACTORY_CLASS, true, loader);
            Method byPath = factoryClass.getMethod("byPath", Path.class);
            byPath.setAccessible(true);
            Object background = byPath.invoke(backgroundFactory, processedFile.toPath());
            invoke(meta, "setServerListBackground", background);
            backgroundApplied = true;
            plugin.getLogger().info("Feather server list background applied (" + processedFile.getName()
                    + ", scale=" + scaleMultiplier + ", brightness=" + brightness + ")");
        } catch (Exception ex) {
            plugin.getLogger().log(Level.WARNING, "Could not apply Feather server list background", ex);
        }
    }

    private File resolveSourceFile(String fileName, String sourceName) {
        if (sourceName != null && !sourceName.isBlank()) {
            return new File(plugin.getDataFolder(), sourceName);
        }
        return new File(plugin.getDataFolder(), fileName);
    }

    private static Object invokeStatic(ClassLoader loader, String methodName) throws ReflectiveOperationException {
        Class<?> apiClass = Class.forName("net.digitalingot.feather.serverapi.api.FeatherAPI", true, loader);
        Method method = apiClass.getMethod(methodName);
        method.setAccessible(true);
        return method.invoke(null);
    }

    private static Object invoke(Object target, String methodName, Object... args) throws ReflectiveOperationException {
        Method match = null;
        for (Method method : target.getClass().getMethods()) {
            if (!method.getName().equals(methodName) || method.getParameterCount() != args.length) {
                continue;
            }
            if (!parametersMatch(method.getParameterTypes(), args)) {
                continue;
            }
            match = method;
            break;
        }
        if (match == null) {
            throw new NoSuchMethodException(methodName);
        }
        match.setAccessible(true);
        return match.invoke(target, args);
    }

    private static boolean parametersMatch(Class<?>[] parameterTypes, Object[] args) {
        if (parameterTypes.length != args.length) {
            return false;
        }
        for (int i = 0; i < parameterTypes.length; i++) {
            if (args[i] == null) {
                continue;
            }
            Class<?> param = parameterTypes[i];
            if (!param.isInstance(args[i])) {
                if (param.isPrimitive() || param.isAssignableFrom(args[i].getClass())) {
                    continue;
                }
                return false;
            }
        }
        return true;
    }

    private ClassLoader featherClassLoader() {
        Plugin feather = plugin.getServer().getPluginManager().getPlugin("FeatherServerAPI");
        return feather != null && feather.isEnabled() ? feather.getClass().getClassLoader() : null;
    }
}
