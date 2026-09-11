package net.rarsmp.rarutils.security;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.chat.Node;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDeclareCommands;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPluginMessage;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class PluginHiderPacketListener extends PacketListenerAbstract {

    private static final byte FLAG_HAS_REDIRECT = 0x8;

    private final PluginHiderService service;

    PluginHiderPacketListener(PluginHiderService service) {
        super(PacketListenerPriority.HIGHEST);
        this.service = service;
    }

    @Override
    public void onPacketSend(@NotNull PacketSendEvent event) {
        if (!service.isEnabled()) {
            return;
        }
        if (event.getPacketType() == PacketType.Play.Server.DECLARE_COMMANDS) {
            filterDeclareCommands(event);
            return;
        }
        if (event.getPacketType() == PacketType.Play.Server.PLUGIN_MESSAGE
                || event.getPacketType() == PacketType.Configuration.Server.PLUGIN_MESSAGE) {
            filterPluginMessage(event);
        }
    }

    private void filterDeclareCommands(PacketSendEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        if (service.bypasses(player)) {
            return;
        }

        DeclareCommandsState state = new DeclareCommandsState(event);
        filterNode(player, state, state.rootNode, false);
        state.packet.setNodes(state.newNodes);
        state.packet.write();
    }

    private void filterPluginMessage(PacketSendEvent event) {
        Player player = event.getPlayer() instanceof Player p ? p : null;
        if (player != null && service.bypasses(player)) {
            return;
        }

        WrapperPlayServerPluginMessage message = new WrapperPlayServerPluginMessage(event);
        String channel = message.getChannelName().toString();
        if (!channel.equals("minecraft:register") && !channel.equals("minecraft:unregister")) {
            return;
        }

        byte[] data = message.getData();
        if (data == null || data.length == 0) {
            return;
        }

        String payload = new String(data, StandardCharsets.UTF_8);
        String[] channels = payload.split("\0");
        List<String> kept = new ArrayList<>();
        for (String entry : channels) {
            if (entry.isEmpty()) {
                continue;
            }
            if (service.shouldShowChannel(player, entry)) {
                kept.add(entry);
            }
        }
        if (kept.size() == channels.length) {
            return;
        }
        if (kept.isEmpty()) {
            event.setCancelled(true);
            return;
        }
        message.setData(String.join("\0", kept).getBytes(StandardCharsets.UTF_8));
        message.write();
    }

    private void filterNode(Player player, DeclareCommandsState state, @Nullable Node node, boolean alwaysAdd) {
        if (node == null || node.getChildren() == null || node.getChildren().isEmpty()) {
            return;
        }

        List<Integer> newChildren = new ArrayList<>();
        int childIndex = -1;
        for (Integer index : node.getChildren()) {
            childIndex++;
            if (index == null) {
                continue;
            }
            Node child = state.originalNodes.get(index);
            if (child == null) {
                continue;
            }

            String name = child.getName().orElse("");
            boolean show = alwaysAdd || service.shouldShowCommand(player, name);
            if (!show && name.contains(":")) {
                show = alwaysAdd || service.shouldShowCommand(player, name.substring(name.indexOf(':') + 1));
            }
            if (!show) {
                continue;
            }

            Integer translated = state.indexMap.get(index);
            if (translated != null) {
                newChildren.add(translated);
                continue;
            }

            int newIndex = state.newNodes.size();
            newChildren.add(newIndex);
            node.getChildren().set(childIndex, newIndex);
            state.newNodes.add(child);
            state.indexMap.put(index, newIndex);

            filterNode(player, state, child, true);
            handleRedirect(state, child);
        }
        node.setChildren(newChildren);
    }

    private void handleRedirect(DeclareCommandsState state, @Nullable Node node) {
        if (node == null || !hasRedirect(node)) {
            return;
        }
        int oldIndex = node.getRedirectNodeIndex();
        Node redirected = state.originalNodes.get(oldIndex);
        if (redirected == null) {
            return;
        }

        Integer translated = state.indexMap.get(oldIndex);
        if (translated != null) {
            node.setRedirectNodeIndex(translated);
            return;
        }

        int newIndex = state.newNodes.size();
        node.setRedirectNodeIndex(newIndex);
        state.newNodes.add(redirected);
        state.indexMap.put(oldIndex, newIndex);
        handleRedirect(state, redirected);
    }

    private static boolean hasRedirect(@NotNull Node node) {
        return (node.getFlags() & FLAG_HAS_REDIRECT) == FLAG_HAS_REDIRECT && node.getRedirectNodeIndex() != 0;
    }

    private static final class DeclareCommandsState {
        private final WrapperPlayServerDeclareCommands packet;
        private final List<Node> originalNodes;
        private final Node rootNode;
        private final List<Node> newNodes = new ArrayList<>();
        private final Map<Integer, Integer> indexMap = new HashMap<>();

        DeclareCommandsState(PacketSendEvent event) {
            packet = new WrapperPlayServerDeclareCommands(event);
            originalNodes = packet.getNodes();
            rootNode = originalNodes.get(packet.getRootIndex());
            newNodes.add(rootNode);
        }
    }
}
