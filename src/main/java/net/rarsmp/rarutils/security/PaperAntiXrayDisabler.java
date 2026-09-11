package net.rarsmp.rarutils.security;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.World;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.Executor;
import java.util.logging.Level;

/**
 * Configures Paper's built-in chunk anti-xray (engine 1/2) or disables it when
 * RarUtils block-change masking should be the only layer.
 */
public final class PaperAntiXrayDisabler {

    private PaperAntiXrayDisabler() {
    }

    public static void configureIfNeeded(RarUtils plugin) {
        // Paper's engine is the primary anti-xray layer and must be configured regardless of
        // whether RarUtils' own client-side masking (anti-xray.enabled) is on — that flag only
        // controls the redundant sendBlockChange layer.
        boolean ultraMode = plugin.getSecurityConfig().getBoolean("anti-xray.ultra-mode", false);
        if (ultraMode || plugin.getSecurityConfig().getBoolean("anti-xray.disable-paper-antixray", false)) {
            disableAllWorlds(plugin);
            if (ultraMode) {
                plugin.getLogger().info("Ultra anti-xray active — Paper ore obfuscator disabled.");
            }
            return;
        }
        if (!plugin.getSecurityConfig().getBoolean("anti-xray.use-paper-engine", true)) {
            return;
        }
        int enabled = 0;
        for (World world : Bukkit.getWorlds()) {
            if (enableForWorld(plugin, world)) {
                enabled++;
            }
        }
        if (enabled > 0) {
            plugin.getLogger().info("Enabled Paper anti-xray engine in " + enabled + " world(s).");
        } else {
            plugin.getLogger().warning("Could not enable Paper anti-xray via reflection. "
                    + "Enable anticheat.anti-xray in paper-world-defaults.yml (engine-mode: 2).");
        }
    }

    /** @deprecated use {@link #configureIfNeeded(RarUtils)} */
    @Deprecated
    public static void disableIfConfigured(RarUtils plugin) {
        configureIfNeeded(plugin);
    }

    private static void disableAllWorlds(RarUtils plugin) {
        int disabled = 0;
        for (World world : Bukkit.getWorlds()) {
            if (disableForWorld(plugin, world)) {
                disabled++;
            }
        }
        if (disabled > 0) {
            plugin.getLogger().info("Disabled Paper anti-xray in " + disabled + " world(s).");
        }
    }

    public static boolean disableForWorld(RarUtils plugin, World world) {
        if (setEnabled(world, false)) {
            return disableViaController(world);
        }
        return false;
    }

    public static boolean enableForWorld(RarUtils plugin, World world) {
        if (!setEnabled(world, true)) {
            return false;
        }
        setEngineMode(world, plugin.getSecurityConfig().getInt("anti-xray.paper-engine-mode", 2));
        return applyController(world, plugin);
    }

    private static boolean setEnabled(World world, boolean enabled) {
        try {
            Object antiXray = readAntiXrayConfig(world);
            if (antiXray == null) {
                return false;
            }
            Field enabledField = antiXray.getClass().getField("enabled");
            enabledField.setAccessible(true);
            enabledField.setBoolean(antiXray, enabled);
            return true;
        } catch (ReflectiveOperationException ex) {
            return false;
        }
    }

    private static void setEngineMode(World world, int mode) {
        try {
            Object antiXray = readAntiXrayConfig(world);
            if (antiXray == null) {
                return;
            }
            for (String fieldName : new String[]{"engineMode", "engine-mode"}) {
                try {
                    Field engineField = antiXray.getClass().getField(fieldName);
                    engineField.setAccessible(true);
                    Object value = engineField.get(antiXray);
                    if (value instanceof Enum<?>) {
                        Object[] constants = value.getClass().getEnumConstants();
                        if (constants != null && mode >= 1 && mode <= constants.length) {
                            engineField.set(antiXray, constants[mode - 1]);
                        }
                    } else {
                        engineField.setInt(antiXray, mode);
                    }
                    return;
                } catch (NoSuchFieldException ignored) {
                }
            }
        } catch (ReflectiveOperationException ignored) {
        }
    }

    private static boolean applyController(World world, RarUtils plugin) {
        try {
            Method getHandle = world.getClass().getMethod("getHandle");
            Object serverLevel = getHandle.invoke(world);
            Object controller = createAntiXrayController(serverLevel);
            if (controller == null) {
                return isAntiXrayActive(serverLevel);
            }
            Field controllerField = findField(serverLevel.getClass(), "chunkPacketBlockController");
            if (controllerField == null) {
                return false;
            }
            controllerField.setAccessible(true);
            controllerField.set(serverLevel, controller);
            return true;
        } catch (ReflectiveOperationException ex) {
            plugin.getLogger().log(Level.FINE, "Paper anti-xray controller swap failed for "
                    + world.getName() + ": " + ex.getMessage());
            return setEnabled(world, true);
        }
    }

    private static Object createAntiXrayController(Object serverLevel) throws ReflectiveOperationException {
        ClassLoader loader = serverLevel.getClass().getClassLoader();
        Class<?> levelClass = Class.forName("net.minecraft.world.level.Level", true, loader);
        Class<?> antiXrayClass = Class.forName(
                "io.papermc.paper.antixray.ChunkPacketBlockControllerAntiXray", true, loader);

        Object executor = resolveServerExecutor(serverLevel);
        if (executor == null) {
            return null;
        }

        Constructor<?> ctor = antiXrayClass.getConstructor(levelClass, Executor.class);
        return ctor.newInstance(serverLevel, executor);
    }

    private static Object resolveServerExecutor(Object serverLevel) throws ReflectiveOperationException {
        Method getServer = findMethod(serverLevel.getClass(), "getServer");
        if (getServer == null) {
            return null;
        }
        Object minecraftServer = getServer.invoke(serverLevel);
        for (String methodName : new String[]{"executor", "getExecutor"}) {
            Method executorMethod = findMethod(minecraftServer.getClass(), methodName);
            if (executorMethod != null) {
                return executorMethod.invoke(minecraftServer);
            }
        }
        Field executorField = findField(minecraftServer.getClass(), "executor");
        if (executorField != null) {
            return executorField.get(minecraftServer);
        }
        return null;
    }

    private static boolean isAntiXrayActive(Object serverLevel) {
        try {
            Field controllerField = findField(serverLevel.getClass(), "chunkPacketBlockController");
            if (controllerField == null) {
                return false;
            }
            controllerField.setAccessible(true);
            Object controller = controllerField.get(serverLevel);
            if (controller == null) {
                return false;
            }
            Class<?> controllerClass = Class.forName("io.papermc.paper.antixray.ChunkPacketBlockController");
            Object noOp = controllerClass.getField("NO_OPERATION_INSTANCE").get(null);
            return controller != noOp
                    && controller.getClass().getName().contains("ChunkPacketBlockControllerAntiXray");
        } catch (ReflectiveOperationException ex) {
            return false;
        }
    }

    private static boolean disableViaController(World world) {
        try {
            Method getHandle = world.getClass().getMethod("getHandle");
            Object serverLevel = getHandle.invoke(world);
            Class<?> controllerClass = Class.forName("io.papermc.paper.antixray.ChunkPacketBlockController");
            Object noOp = controllerClass.getField("NO_OPERATION_INSTANCE").get(null);
            Field controllerField = findField(serverLevel.getClass(), "chunkPacketBlockController");
            if (controllerField == null) {
                return false;
            }
            controllerField.setAccessible(true);
            controllerField.set(serverLevel, noOp);
            return true;
        } catch (ReflectiveOperationException ignored) {
            return false;
        }
    }

    private static Object readAntiXrayConfig(World world) {
        try {
            Method getHandle = world.getClass().getMethod("getHandle");
            Object serverLevel = getHandle.invoke(world);
            Method paperConfig = findMethod(serverLevel.getClass(), "paperConfig");
            if (paperConfig == null) {
                paperConfig = findMethod(serverLevel.getClass(), "paperConfiguration");
            }
            if (paperConfig == null) {
                return null;
            }
            Object config = paperConfig.invoke(serverLevel);
            Object anticheat = readField(config, "anticheat");
            if (anticheat == null) {
                return null;
            }
            return readField(anticheat, "antiXray", "anti-xray", "antiXRay");
        } catch (ReflectiveOperationException ex) {
            return null;
        }
    }

    private static Object readField(Object target, String... names) throws ReflectiveOperationException {
        for (String name : names) {
            try {
                Field field = target.getClass().getField(name);
                field.setAccessible(true);
                return field.get(target);
            } catch (NoSuchFieldException ignored) {
            }
        }
        return null;
    }

    private static Field findField(Class<?> type, String name) {
        Class<?> current = type;
        while (current != null) {
            try {
                Field field = current.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
                current = current.getSuperclass();
            }
        }
        return null;
    }

    private static Method findMethod(Class<?> type, String name) {
        Class<?> current = type;
        while (current != null) {
            try {
                Method method = current.getDeclaredMethod(name);
                method.setAccessible(true);
                return method;
            } catch (NoSuchMethodException ignored) {
                current = current.getSuperclass();
            }
        }
        return null;
    }
}