package work.mxwilbur.economy.database;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;
import redis.clients.jedis.JedisPubSub;
import work.mxwilbur.economy.Economy;
import work.mxwilbur.economy.util.MoneyFormatter;

import java.util.UUID;

public class RedisManager {
    private static final double BALANCE_EPSILON = 1.0E-6;

    private final JedisPool pool;
    private final Economy plugin;
    private final UUID instanceId;
    private JedisPubSub pubSub;
    private Jedis listenerJedis;
    private volatile boolean connected;

    public RedisManager(Economy plugin) {
        this.plugin = plugin;
        this.instanceId = UUID.randomUUID();
        String host = plugin.getConfig().getString("redis.host");
        int port = plugin.getConfig().getInt("redis.port");
        String username = plugin.getConfig().getString("redis.username");
        String password = plugin.getConfig().getString("redis.password");
        assert username != null;
        if (!username.isEmpty()) {
            this.pool = new JedisPool(host, port, username, password);
        } else {
            this.pool = new JedisPool(host, port);
        }

        this.connected = verifyConnection();
        if (!this.connected) {
            plugin.getLogger().warning("Redis is unavailable. Cross-instance balance sync is disabled.");
        } else {
            plugin.getLogger().info("Redis instance ID for this boot: " + this.instanceId);
        }
    }

    public void sendUpdate(String channel, String jsonMessage) {
        if (!connected) {
            return;
        }

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try (Jedis jedis = pool.getResource()) {
                jedis.publish(channel, jsonMessage);
            } catch (Exception e) {
                connected = false;
                plugin.getLogger().warning("Failed to publish Redis message. Disabling cross-instance sync.");
            }
        });
    }

    public void sendBalanceUpdate(UUID uuid, double balance) {
        if (!connected) {
            return;
        }

        JsonObject json = new JsonObject();
        json.addProperty("uuid", uuid.toString());
        json.addProperty("balance", balance);
        json.addProperty("source", instanceId.toString());
        sendUpdate("economy-channel", json.toString());
    }

    public boolean isConnected() {
        return connected;
    }

    public void startListening() {
        if (!connected) {
            return;
        }

        new Thread(() -> {
            try {
                this.listenerJedis = pool.getResource();
                this.pubSub = new JedisPubSub() {
                    @Override
                    public void onMessage(String channel, String message) {
                        JsonObject json = new Gson().fromJson(message, JsonObject.class);
                        if (json == null || !json.has("uuid") || !json.has("balance")) {
                            return;
                        }

                        String source = json.has("source") ? json.get("source").getAsString().trim() : "";
                        if (instanceId.toString().equals(source)) {
                            return;
                        }

                        UUID uuid = UUID.fromString(json.get("uuid").getAsString());
                        double newBalance = json.get("balance").getAsDouble();
                        double currentBalance = plugin.getBalance(uuid);

                        if (Math.abs(currentBalance - newBalance) < BALANCE_EPSILON) {
                            return;
                        }

                        plugin.updateCache(uuid, newBalance);

                        Player player = Bukkit.getPlayer(uuid);

                        if (player != null) {
                            Bukkit.getScheduler().runTask(plugin, () -> {
                                player.sendMessage(Component.text("Your balance was updated to " + MoneyFormatter.format(newBalance) + " from another server instance.").color(NamedTextColor.GREEN));
                            });
                        }
                    }
                };

                this.listenerJedis.subscribe(pubSub, "economy-channel");
            } catch (Exception e) {
                if (plugin.isEnabled()) {
                    connected = false;
                    plugin.getLogger().warning("Redis listener stopped. Cross-instance balance sync is disabled.");
                }
            } finally {
                if (this.listenerJedis != null) {
                    this.listenerJedis.close();
                }
            }
        }, "Economy-Redis-Listener").start();
    }

    public void close() {
        if (pubSub != null) {
            try {
                pubSub.unsubscribe();
            } catch (Exception ignored) {}
        }
        if (listenerJedis != null) {
            try {
                listenerJedis.close();
            } catch (Exception ignored) {}
        }

        if (pool != null) {
            pool.close();
        }
    }

    private boolean verifyConnection() {
        try (Jedis jedis = pool.getResource()) {
            String pong = jedis.ping();
            return "PONG".equalsIgnoreCase(pong);
        } catch (Exception e) {
            return false;
        }
    }
}