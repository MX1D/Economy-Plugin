package work.mxwilbur.economy.managers;

import work.mxwilbur.economy.data.TradeRequest;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class TradeRequestManager {
    private static final long REQUEST_TTL_MILLIS = 30_000L;

    private final Map<UUID, Map<UUID, TradeRequest>> inboundByTarget = new ConcurrentHashMap<>();
    private final Map<UUID, TradeRequest> outboundByRequester = new ConcurrentHashMap<>();

    public void createRequest(UUID requester, UUID target) {
        long now = System.currentTimeMillis();
        clearOutbound(requester);

        TradeRequest request = new TradeRequest(requester, target, now + REQUEST_TTL_MILLIS);
        inboundByTarget.computeIfAbsent(target, ignored -> new ConcurrentHashMap<>()).put(requester, request);
        outboundByRequester.put(requester, request);
    }

    public TradeRequest getRequest(UUID target) {
        List<TradeRequest> inbound = getInboundRequests(target);
        if (inbound.isEmpty()) {
            return null;
        }
        return inbound.getFirst();
    }

    public List<TradeRequest> getInboundRequests(UUID target) {
        long now = System.currentTimeMillis();
        Map<UUID, TradeRequest> requests = inboundByTarget.get(target);
        if (requests == null || requests.isEmpty()) {
            return List.of();
        }

        List<TradeRequest> valid = new ArrayList<>();
        for (TradeRequest request : new ArrayList<>(requests.values())) {
            if (request.isExpired(now)) {
                remove(request);
                continue;
            }
            valid.add(request);
        }

        valid.sort(Comparator.comparingLong(TradeRequest::expiresAtMillis));
        return valid;
    }

    public boolean accept(UUID target, UUID requester) {
        TradeRequest request = getRequest(target, requester);
        if (request == null) {
            return false;
        }
        remove(request);
        return true;
    }

    public boolean deny(UUID target, UUID requester) {
        TradeRequest request = getRequest(target, requester);
        if (request == null) {
            return false;
        }
        remove(request);
        return true;
    }

//    public void clearPlayer(UUID playerUuid) {
//        Map<UUID, TradeRequest> inbound = inboundByTarget.remove(playerUuid);
//        if (inbound != null) {
//            for (TradeRequest request : inbound.values()) {
//                outboundByRequester.remove(request.requester());
//            }
//        }
//
//        clearOutbound(playerUuid);
//    }

    private TradeRequest getRequest(UUID target, UUID requester) {
        Map<UUID, TradeRequest> requests = inboundByTarget.get(target);
        if (requests == null) {
            return null;
        }

        TradeRequest request = requests.get(requester);
        if (request == null) {
            return null;
        }

        if (request.isExpired(System.currentTimeMillis())) {
            remove(request);
            return null;
        }
        return request;
    }

    private void clearOutbound(UUID requester) {
        TradeRequest outbound = outboundByRequester.remove(requester);
        if (outbound == null) {
            return;
        }

        Map<UUID, TradeRequest> inbound = inboundByTarget.get(outbound.target());
        if (inbound == null) {
            return;
        }

        inbound.remove(requester);
        if (inbound.isEmpty()) {
            inboundByTarget.remove(outbound.target());
        }
    }

    private void remove(TradeRequest request) {
        Map<UUID, TradeRequest> inbound = inboundByTarget.get(request.target());
        if (inbound != null) {
            inbound.remove(request.requester());
            if (inbound.isEmpty()) {
                inboundByTarget.remove(request.target());
            }
        }
        outboundByRequester.remove(request.requester());
    }
}



