package work.mxwilbur.economy.data;

import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public class TradeSession {
    private final UUID sessionId;
    private final UUID playerA;
    private final UUID playerB;
    private final List<ItemStack> offerA;
    private final List<ItemStack> offerB;

    private double coinsA;
    private double coinsB;
    private boolean acceptedA;
    private boolean acceptedB;
    private boolean finalizing;

    public TradeSession(UUID sessionId, UUID playerA, UUID playerB, int offerSlotCount) {
        this.sessionId = sessionId;
        this.playerA = playerA;
        this.playerB = playerB;
        this.offerA = new ArrayList<>(Collections.nCopies(offerSlotCount, null));
        this.offerB = new ArrayList<>(Collections.nCopies(offerSlotCount, null));
    }

    public UUID sessionId() {
        return sessionId;
    }

    public UUID playerA() {
        return playerA;
    }

    public UUID playerB() {
        return playerB;
    }

    public boolean isParticipant(UUID playerUuid) {
        return playerA.equals(playerUuid) || playerB.equals(playerUuid);
    }

//    public UUID getOtherPlayer(UUID playerUuid) {
//        if (playerA.equals(playerUuid)) {
//            return playerB;
//        }
//        if (playerB.equals(playerUuid)) {
//            return playerA;
//        }
//        throw new IllegalArgumentException("Player is not in this trade session");
//    }
//
//    public boolean isPlayerA(UUID playerUuid) {
//        return playerA.equals(playerUuid);
//    }

    public List<ItemStack> getOwnOffer(UUID playerUuid) {
        return playerA.equals(playerUuid) ? offerA : offerB;
    }

    public List<ItemStack> getOtherOffer(UUID playerUuid) {
        return playerA.equals(playerUuid) ? offerB : offerA;
    }

    public void setOwnOfferSlot(UUID playerUuid, int offerIndex, ItemStack itemStack) {
        List<ItemStack> ownOffer = getOwnOffer(playerUuid);
        ownOffer.set(offerIndex, itemStack == null ? null : itemStack.clone());
    }

    public List<ItemStack> copyOfferFor(UUID playerUuid) {
        List<ItemStack> src = getOwnOffer(playerUuid);
        List<ItemStack> copy = new ArrayList<>(src.size());
        for (ItemStack item : src) {
            copy.add(item == null ? null : item.clone());
        }
        return copy;
    }

    public double getOwnCoins(UUID playerUuid) {
        return playerA.equals(playerUuid) ? coinsA : coinsB;
    }

    public double getOtherCoins(UUID playerUuid) {
        return playerA.equals(playerUuid) ? coinsB : coinsA;
    }

    public void setOwnCoins(UUID playerUuid, double amount) {
        if (playerA.equals(playerUuid)) {
            coinsA = amount;
        } else {
            coinsB = amount;
        }
    }

    public boolean isOwnAccepted(UUID playerUuid) {
        return playerA.equals(playerUuid) ? acceptedA : acceptedB;
    }

    public boolean isOtherAccepted(UUID playerUuid) {
        return playerA.equals(playerUuid) ? acceptedB : acceptedA;
    }

    public void setOwnAccepted(UUID playerUuid, boolean value) {
        if (playerA.equals(playerUuid)) {
            acceptedA = value;
        } else {
            acceptedB = value;
        }
    }

    public void resetAcceptances() {
        acceptedA = false;
        acceptedB = false;
    }

    public boolean bothAccepted() {
        return acceptedA && acceptedB;
    }

    public boolean isFinalizing() {
        return finalizing;
    }

    public void setFinalizing(boolean finalizing) {
        this.finalizing = finalizing;
    }
}

