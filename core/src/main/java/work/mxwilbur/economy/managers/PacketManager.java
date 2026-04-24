package work.mxwilbur.economy.managers;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import work.mxwilbur.economy.Economy;
import work.mxwilbur.economy.data.NpcData;
import work.mxwilbur.economy.gui.AhGui;
import work.mxwilbur.economy.gui.ShopGui;
import work.mxwilbur.economy.interfaces.PacketHandler;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public class PacketManager implements Listener {

    private final Economy plugin;
    private final PacketHandler handler;
    private final AhGui ahGui = new AhGui();

    private final List<NpcData> registry = new ArrayList<>();
    private final Map<Integer, NpcData> entityIdMap = new ConcurrentHashMap<>();
    private final Map<Integer, NpcData> spawnIdMap = new ConcurrentHashMap<>();

    public PacketManager(Economy plugin) {
        this.plugin = plugin;

        PacketHandler loadedHandler = null;
        String version = Bukkit.getMinecraftVersion();

        try {
            String className;
            if (version.startsWith("1.21")) {
                className = "work.mxwilbur.economy.handlers.PacketHandler_1_21";
            } else if (version.startsWith("1.20.6")) {
                className = "work.mxwilbur.economy.handlers.PacketHandler_1_20";
            } else {
                throw new IllegalStateException("Unsupported server version: " + version);
            }

            Class<?> clazz = Class.forName(className);

            loadedHandler = (PacketHandler) clazz.getConstructor(Economy.class, java.util.function.BiConsumer.class)
                    .newInstance(plugin, (java.util.function.BiConsumer<Integer, Player>) this::handleNpcClick);

            plugin.getLogger().info("Successfully loaded NMS handler for " + version);

        } catch (Exception e) {
            plugin.getLogger().severe("Failed to load NMS packet handler for version " + version);
            e.printStackTrace();
            plugin.getServer().getPluginManager().disablePlugin(plugin);
        }

        this.handler = loadedHandler;
        if (this.handler != null) {
            List<NpcData> dbNpcs;
            try {
                dbNpcs = plugin.getNpcRepository().listNpcs();
            } catch (SQLException e) {
                throw new RuntimeException(e);
            }

            for (NpcData data : dbNpcs) {
                registerNpc(data);
            }

            for (Player player : Bukkit.getOnlinePlayers()) {
                handler.injectPlayer(player);
            }

            loadAllNpcs();
        }
    }

    private void registerNpc(NpcData data) {
        if (!registry.contains(data)) {
            registry.add(data);
        }
        spawnIdMap.put(data.spawnId(), data);
    }

    private void loadAllNpcs() {
        for (NpcData data : registry) {
            spawnNpcForEveryone(data);
        }
    }

    public void loadNpc(NpcData npcData) {
        registerNpc(npcData);
        spawnNpcForEveryone(npcData);
    }

    private void spawnNpcForEveryone(NpcData npcData) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            int entityId = handler.sendNpcSpawn(player, npcData);
            handler.sendEntityMetadata(player, entityId, npcData);
            entityIdMap.put(entityId, npcData);
            npcData.setEntityId(entityId);
        }
    }

    public void unloadNpc(int spawnedId) {
        NpcData npcData = spawnIdMap.get(spawnedId);
        if (npcData == null) {
            plugin.getLogger().warning("Tried to unload NPC with SpawnID " + spawnedId + " but it does not exist.");
            return;
        }

        registry.remove(npcData);
        spawnIdMap.remove(spawnedId);
        entityIdMap.values().remove(npcData);

        for (Player player : Bukkit.getOnlinePlayers()) {
            handler.sendNpcDespawn(player, npcData.entityId());
        }
        handler.invalidateCache(npcData.runtimeId());
    }

    public void openVirtualSignInput(Player player, String line0, String line1, Consumer<String> onSubmit) {
        handler.openVirtualSignInput(player, line0, line1, onSubmit);
    }

    private void handleNpcClick(int entityId, Player player) {
        if (entityIdMap.containsKey(entityId)) {
            NpcData data = entityIdMap.get(entityId);

            if ("auction_house".equals(data.id())) {
                plugin.getLogger().info("Auction House Clicked! Player: " + player.getName());
                player.openInventory(ahGui.getInventory());
            } else if (data.id().startsWith("shop-")) {
                plugin.getLogger().info("Shop NPC Clicked! Player: " + player.getName() + ", NPC ID: " + data.id());
                player.openInventory(new ShopGui(plugin, data.id().replace("shop-", "")).getInventory());
            }
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (handler == null) return;

        Player player = event.getPlayer();
        handler.injectPlayer(player);

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;

            for (NpcData data : registry) {
                int entityId = handler.sendNpcSpawn(player, data);
                handler.sendEntityMetadata(player, entityId, data);

                entityIdMap.put(entityId, data);
                data.setEntityId(entityId);
            }
        }, 20L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (handler != null) {
            handler.ejectPlayer(event.getPlayer());
        }
    }
}