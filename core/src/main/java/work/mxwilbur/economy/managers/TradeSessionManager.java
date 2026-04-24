package work.mxwilbur.economy.managers;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import work.mxwilbur.economy.data.TradeSession;
import work.mxwilbur.economy.gui.TradeGui;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class TradeSessionManager {
    private final Map<UUID, TradeSession> sessionsById = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> sessionIdByPlayer = new ConcurrentHashMap<>();
    private final Map<UUID, TradeGui> tradeGuiByViewer = new ConcurrentHashMap<>();
    private final Set<UUID> suppressedCloseHandling = ConcurrentHashMap.newKeySet();

    public TradeSession createSession(UUID playerA, UUID playerB) {
        if (getActiveSession(playerA) != null || getActiveSession(playerB) != null) {
            return null;
        }

        TradeSession session = new TradeSession(UUID.randomUUID(), playerA, playerB, TradeGui.LEFT_OFFER_SLOTS.length);
        sessionsById.put(session.sessionId(), session);
        sessionIdByPlayer.put(playerA, session.sessionId());
        sessionIdByPlayer.put(playerB, session.sessionId());
        return session;
    }

    public TradeSession getActiveSession(UUID playerUuid) {
        UUID sessionId = sessionIdByPlayer.get(playerUuid);
        if (sessionId == null) {
            return null;
        }
        return sessionsById.get(sessionId);
    }

    public TradeSession getSession(UUID sessionId) {
        return sessionsById.get(sessionId);
    }

    public boolean hasActiveSession(UUID playerUuid) {
        return getActiveSession(playerUuid) != null;
    }

    public void openSession(TradeSession session, Player playerA, Player playerB) {
        TradeGui guiA = new TradeGui(session, playerA.getUniqueId());
        TradeGui guiB = new TradeGui(session, playerB.getUniqueId());
        tradeGuiByViewer.put(playerA.getUniqueId(), guiA);
        tradeGuiByViewer.put(playerB.getUniqueId(), guiB);

        guiA.render(playerA.getName(), playerB.getName());
        guiB.render(playerB.getName(), playerA.getName());

        playerA.openInventory(guiA.getInventory());
        playerB.openInventory(guiB.getInventory());
    }

    public TradeGui getGui(UUID playerUuid) {
        return tradeGuiByViewer.get(playerUuid);
    }

    public void renderSession(TradeSession session) {
        OfflinePlayer a = Bukkit.getOfflinePlayer(session.playerA());
        OfflinePlayer b = Bukkit.getOfflinePlayer(session.playerB());
        String aName = a.getName() == null ? "Player A" : a.getName();
        String bName = b.getName() == null ? "Player B" : b.getName();

        TradeGui guiA = tradeGuiByViewer.get(session.playerA());
        TradeGui guiB = tradeGuiByViewer.get(session.playerB());
        if (guiA != null) {
            guiA.render(aName, bName);
        }
        if (guiB != null) {
            guiB.render(bName, aName);
        }
    }

    public void syncOfferFromInventory(TradeSession session, UUID playerUuid, Inventory topInventory) {
        int[] ownSlots = TradeGui.LEFT_OFFER_SLOTS;
        for (int i = 0; i < ownSlots.length; i++) {
            session.setOwnOfferSlot(playerUuid, i, topInventory.getItem(ownSlots[i]));
        }
    }

    public void removeSession(TradeSession session) {
        sessionsById.remove(session.sessionId());
        sessionIdByPlayer.remove(session.playerA());
        sessionIdByPlayer.remove(session.playerB());
        tradeGuiByViewer.remove(session.playerA());
        tradeGuiByViewer.remove(session.playerB());
    }

    public List<TradeSession> getActiveSessionsSnapshot() {
        return new ArrayList<>(sessionsById.values());
    }

    public void suppressNextClose(UUID playerUuid) {
        suppressedCloseHandling.add(playerUuid);
    }

    public boolean consumeSuppressedClose(UUID playerUuid) {
        return suppressedCloseHandling.remove(playerUuid);
    }

    public Set<UUID> getParticipants(TradeSession session) {
        Set<UUID> participants = new HashSet<>();
        participants.add(session.playerA());
        participants.add(session.playerB());
        return participants;
    }
}

