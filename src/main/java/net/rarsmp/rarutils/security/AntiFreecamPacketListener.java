package net.rarsmp.rarutils.security;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.world.chunk.Column;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerChunkData;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

final class AntiFreecamPacketListener extends PacketListenerAbstract {

    private final AntiFreecamService service;

    AntiFreecamPacketListener(AntiFreecamService service) {
        this.service = service;
    }

    @Override
    public void onPacketSend(@NotNull PacketSendEvent event) {
        if (!service.strictChunkLoadingEnabled()) {
            return;
        }
        if (event.getPacketType() != PacketType.Play.Server.CHUNK_DATA) {
            return;
        }
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        if (SecurityUtil.bypasses(service.getPlugin(), player)) {
            return;
        }

        WrapperPlayServerChunkData wrapper = new WrapperPlayServerChunkData(event);
        Column column = wrapper.getColumn();
        if (column == null) {
            return;
        }
        if (!service.shouldSendChunk(player, column.getX(), column.getZ())) {
            event.setCancelled(true);
            return;
        }
        service.trackChunkSent(player, column.getX(), column.getZ());
    }
}
