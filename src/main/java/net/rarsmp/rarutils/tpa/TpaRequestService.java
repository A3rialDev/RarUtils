package net.rarsmp.rarutils.tpa;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class TpaRequestService {

    private final RarUtils plugin;
    private final Map<String, TpaRequest> requests = new ConcurrentHashMap<>();
    private final Map<UUID, List<String>> sentRequests = new ConcurrentHashMap<>();
    private final Map<UUID, List<String>> receivedRequests = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> autoAcceptCache = new ConcurrentHashMap<>();
    private final Map<UUID, Long> sendCooldowns = new ConcurrentHashMap<>();
    private BukkitTask expiryTask;

    public TpaRequestService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void start() {
        expiryTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (TpaRequest request : List.copyOf(requests.values())) {
                if (request.isExpired()) {
                    removeRequest(request.getId());
                }
            }
        }, 100L, 100L);
    }

    public void shutdown() {
        if (expiryTask != null) {
            expiryTask.cancel();
        }
        requests.clear();
        sentRequests.clear();
        receivedRequests.clear();
        autoAcceptCache.clear();
        sendCooldowns.clear();
    }

    public long sendCooldownMillis() {
        return plugin.getTpaConfig().getLong("teleport.send-cooldown-seconds", 10) * 1000L;
    }

    public boolean isOnSendCooldown(UUID uuid) {
        Long expiry = sendCooldowns.get(uuid);
        if (expiry == null) {
            return false;
        }
        if (System.currentTimeMillis() >= expiry) {
            sendCooldowns.remove(uuid);
            return false;
        }
        return true;
    }

    public void setSendCooldown(UUID uuid) {
        sendCooldowns.put(uuid, System.currentTimeMillis() + sendCooldownMillis());
    }

    public TpaRequest createRequest(UUID senderUuid, UUID receiverUuid, String senderName, String receiverName, TpaType type) {
        long expireSeconds = plugin.getTpaConfig().getLong("teleport.request-expire-seconds", 60);
        String id = UUID.randomUUID().toString();
        TpaRequest request = new TpaRequest(id, senderUuid, receiverUuid, senderName, receiverName, type, expireSeconds);
        requests.put(id, request);
        sentRequests.computeIfAbsent(senderUuid, ignored -> new ArrayList<>()).add(id);
        receivedRequests.computeIfAbsent(receiverUuid, ignored -> new ArrayList<>()).add(id);
        return request;
    }

    public void removeRequest(String id) {
        TpaRequest request = requests.remove(id);
        if (request == null) {
            return;
        }
        List<String> sent = sentRequests.get(request.getSenderUuid());
        if (sent != null) {
            sent.remove(id);
        }
        List<String> received = receivedRequests.get(request.getReceiverUuid());
        if (received != null) {
            received.remove(id);
        }
    }

    public TpaRequest claimRequest(String id) {
        TpaRequest request = getRequestById(id);
        if (request == null || request.isExpired()) {
            if (request != null) {
                removeRequest(id);
            }
            return null;
        }
        removeRequest(id);
        return request;
    }

    public TpaRequest getRequestById(String id) {
        return requests.get(id);
    }

    public boolean hasPendingRequest(UUID senderUuid, UUID receiverUuid) {
        return requests.values().stream()
                .anyMatch(r -> r.getSenderUuid().equals(senderUuid)
                        && r.getReceiverUuid().equals(receiverUuid)
                        && !r.isExpired());
    }

    public List<TpaRequest> getRequestsForReceiver(UUID receiverUuid) {
        List<String> ids = receivedRequests.getOrDefault(receiverUuid, List.of());
        return ids.stream()
                .map(requests::get)
                .filter(r -> r != null && !r.isExpired())
                .toList();
    }

    public List<TpaRequest> getRequestsFromSender(UUID senderUuid) {
        List<String> ids = sentRequests.getOrDefault(senderUuid, List.of());
        return ids.stream()
                .map(requests::get)
                .filter(r -> r != null && !r.isExpired())
                .toList();
    }

    public TpaRequest getLatestRequestForReceiver(UUID receiverUuid) {
        return getRequestsForReceiver(receiverUuid).stream()
                .max(Comparator.comparingLong(TpaRequest::getCreatedAt))
                .orElse(null);
    }

    public TpaRequest findRequestBySenderPartial(UUID receiverUuid, String partialSenderName) {
        List<TpaRequest> pending = getRequestsForReceiver(receiverUuid);
        if (pending.isEmpty()) {
            return null;
        }
        String lower = partialSenderName.toLowerCase();
        return pending.stream()
                .filter(r -> r.getSenderName().toLowerCase().startsWith(lower)
                        || r.getSenderName().equalsIgnoreCase(partialSenderName))
                .findFirst()
                .orElse(null);
    }

    public boolean getAutoAccept(UUID uuid) {
        return Boolean.TRUE.equals(autoAcceptCache.get(uuid));
    }

    public void setAutoAccept(UUID uuid, boolean value) {
        autoAcceptCache.put(uuid, value);
    }

    public void toggleAutoAccept(Player player, boolean enabled) {
        setAutoAccept(player.getUniqueId(), enabled);
    }

    public void tryAutoAccept(Player receiver, TpaRequest request) {
        if (request.getType() != TpaType.TPA || !getAutoAccept(receiver.getUniqueId())) {
            return;
        }
        TpaRequest current = getRequestById(request.getId());
        if (current == null || current.isExpired()) {
            return;
        }
        plugin.getTpaGuiListener().acceptRequest(receiver, current);
    }

    public void clearPlayer(UUID uuid) {
        for (TpaRequest request : List.copyOf(requests.values())) {
            if (request.getSenderUuid().equals(uuid) || request.getReceiverUuid().equals(uuid)) {
                removeRequest(request.getId());
            }
        }
        autoAcceptCache.remove(uuid);
        sendCooldowns.remove(uuid);
    }
}
