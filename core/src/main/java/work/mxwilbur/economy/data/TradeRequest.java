package work.mxwilbur.economy.data;

import java.util.UUID;

public record TradeRequest(UUID requester, UUID target, long expiresAtMillis) {
    public boolean isExpired(long nowMillis) {
        return nowMillis > expiresAtMillis;
    }
}

