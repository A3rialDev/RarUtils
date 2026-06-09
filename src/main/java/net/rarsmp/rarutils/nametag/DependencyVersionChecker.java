package net.rarsmp.rarutils.nametag;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.util.PEVersion;
import net.kyori.adventure.text.Component;

public class DependencyVersionChecker {

    public static void checkPacketEventsVersion() {
        final PacketEventsAPI<?> api = PacketEvents.getAPI();

        PEVersion currentPEVersion = api.getVersion();
        ServerVersion outdatedMCVersion = ServerVersion.V_1_21_4;

        boolean isOutdated = currentPEVersion.isOlderThan(new PEVersion(2, 8, 0));
        boolean isUnsupported = api.getServerManager().getVersion().isNewerThan(outdatedMCVersion);

        if (isOutdated && isUnsupported) {
            NameTagService.getInstance().getPlugin().getLogger().warning(String.format("""
                
                Detected PacketEvents version %s, which may not support this Minecraft version (%s).
                Please update PacketEvents: https://modrinth.com/plugin/packetevents
                
                """, currentPEVersion.toStringWithoutSnapshot(), api.getServerManager().getVersion().getReleaseName()));
        }
    }
}
