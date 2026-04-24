package work.mxwilbur.economy.interfaces;

import org.bukkit.entity.Player;
import work.mxwilbur.economy.data.NpcData;

import java.util.function.Consumer;

public interface PacketHandler {
    // Spawns the NPC for a specific player
    int sendNpcSpawn(Player player, NpcData data);

    void sendEntityMetadata(Player player, int entityId, NpcData data);

    // Despawns the NPC for a player
    void sendNpcDespawn(Player player, int entityId);

    // Injects the packet listener into the player's connection
    void injectPlayer(Player player);

    // Removes the packet listener
    void ejectPlayer(Player player);

    void invalidateCache(String s);

    void openVirtualSignInput(Player player, String line0, String line1, Consumer<String> onSubmit);
}

