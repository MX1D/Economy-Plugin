package work.mxwilbur.economy.handlers;

import com.destroystokyo.paper.profile.CraftPlayerProfile;
import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import com.mojang.authlib.GameProfile;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPipeline;
import net.kyori.adventure.text.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Sign;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import work.mxwilbur.economy.Economy;
import work.mxwilbur.economy.data.NpcData;
import work.mxwilbur.economy.interfaces.PacketHandler;

import java.lang.reflect.Field;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public class PacketHandler_1_20 implements PacketHandler {

    private static final String PIPELINE_HANDLER_NAME = "economy_packet_handler";

    private final Economy plugin;
    private final BiConsumer<Integer, Player> onClick;
    private static final Field ENTITY_ID_FIELD;
    private static final Field SIGN_POS_FIELD;
    private static final Field SIGN_LINES_FIELD;

    private final Map<String, ServerPlayer> entityCache = new ConcurrentHashMap<>();
    private final Map<UUID, SignInputSession> signInputSessions = new ConcurrentHashMap<>();

    private record SignInputSession(BlockPos pos, Location location, BlockData originalData, Consumer<String> callback, BukkitTask timeoutTask) {
    }

    static {
        try {
            ENTITY_ID_FIELD = ServerboundInteractPacket.class.getDeclaredField("entityId");
            ENTITY_ID_FIELD.setAccessible(true);
            SIGN_POS_FIELD = findFieldByType(ServerboundSignUpdatePacket.class, BlockPos.class);
            SIGN_LINES_FIELD = findFieldByType(ServerboundSignUpdatePacket.class, String[].class);
        } catch (NoSuchFieldException e) {
            throw new RuntimeException(e);
        }
    }

    private static Field findFieldByType(Class<?> owner, Class<?> type) throws NoSuchFieldException {
        for (Field field : owner.getDeclaredFields()) {
            if (field.getType() == type) {
                field.setAccessible(true);
                return field;
            }
        }
        throw new NoSuchFieldException("No field of type " + type.getName() + " found in " + owner.getName());
    }

    // FIXED: Renamed constructor to match the 1_20 class name
    public PacketHandler_1_20(Economy plugin, BiConsumer<Integer, Player> onClick) {
        this.plugin = plugin;
        this.onClick = onClick;
    }

//    private final Map<Integer, UUID> spawnedNpcs = new HashMap<>();

    @Override
    public int sendNpcSpawn(Player player, NpcData data) {
        ServerPlayer npc = getOrCreateServerPlayer(data);

        npc.setPos(data.location().getX(), data.location().getY(), data.location().getZ());
        npc.setXRot(data.location().getPitch());
        npc.setYRot(data.location().getYaw());

        // FIXED: 1.20.6 only takes 7 arguments here (showHat and listOrder didn't exist yet)
        ClientboundPlayerInfoUpdatePacket.Entry entry = new ClientboundPlayerInfoUpdatePacket.Entry(
                npc.getUUID(),
                npc.getGameProfile(),
                true,
                0,
                GameType.SURVIVAL,
                npc.getDisplayName(),
                null
        );

        Packet<?> infoPacket = new ClientboundPlayerInfoUpdatePacket(
                EnumSet.of(ClientboundPlayerInfoUpdatePacket.Action.ADD_PLAYER),
                List.of(entry)
        );

        Packet<?> spawnPacket = new ClientboundAddEntityPacket(
                npc.getId(),
                npc.getUUID(),
                npc.getX(),
                npc.getY(),
                npc.getZ(),
                npc.getXRot(),
                npc.getYRot(),
                EntityType.PLAYER,
                0,
                Vec3.ZERO,
                (double) npc.getYHeadRot()
        );

        Packet<?> headRotPacket = new ClientboundRotateHeadPacket(npc, (byte) (data.location().getYaw() * 256 / 360));

        ServerGamePacketListenerImpl connection = ((CraftPlayer) player).getHandle().connection;
        connection.send(infoPacket);
        connection.send(spawnPacket);
        connection.send(headRotPacket);

//        spawnedNpcs.put(npc.getId(), npc.getUUID());

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Packet<?> removePacket = new ClientboundPlayerInfoRemovePacket(List.of(npc.getUUID()));
            connection.send(removePacket);
        }, 20L);

        return npc.getId();
    }

    @Override
    public void sendEntityMetadata(Player player, int entityId, NpcData data) {
        ServerPlayer npc = getOrCreateServerPlayer(data);

        var dataValues = npc.getEntityData().getNonDefaultValues();

        if (dataValues != null && !dataValues.isEmpty()) {
            ClientboundSetEntityDataPacket metadataPacket = new ClientboundSetEntityDataPacket(
                    entityId,
                    dataValues
            );

            ServerGamePacketListenerImpl connection = ((CraftPlayer) player).getHandle().connection;
            connection.send(metadataPacket);
        }
    }

    @Override
    public void sendNpcDespawn(Player player, int entityId) {
        ServerGamePacketListenerImpl connection = ((CraftPlayer) player).getHandle().connection;

        ClientboundRemoveEntitiesPacket despawnPacket = new ClientboundRemoveEntitiesPacket(entityId);
        connection.send(despawnPacket);
    }

    public void invalidateCache(String npcId) {
        entityCache.remove(npcId);
    }

    public void openVirtualSignInput(Player player, String line0, String line1, Consumer<String> onSubmit) {
        injectPlayer(player);

        Location base = player.getLocation().getBlock().getLocation();
        int y = Math.min(base.getWorld().getMaxHeight() - 1, base.getBlockY() + 2);
        Location signLocation = new Location(base.getWorld(), base.getBlockX(), y, base.getBlockZ());
        BlockPos pos = new BlockPos(signLocation.getBlockX(), signLocation.getBlockY(), signLocation.getBlockZ());
        BlockData originalData = signLocation.getBlock().getBlockData().clone();

        SignInputSession existing = signInputSessions.remove(player.getUniqueId());
        if (existing != null) {
            existing.timeoutTask().cancel();
            restoreVirtualSign(player, existing);
        }

        BlockData signData = Material.OAK_SIGN.createBlockData();
        player.sendBlockChange(signLocation, signData);

        Sign virtualSign = (Sign) signData.createBlockState();
        SignSide front = virtualSign.getSide(Side.FRONT);

        front.line(0, Component.text(line0 == null ? "" : line0));
        front.line(1, Component.text(line1 == null ? "" : line1));
        front.line(2, Component.empty());
        front.line(3, Component.empty());

        player.sendBlockUpdate(signLocation, virtualSign);

        BukkitTask timeoutTask = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            SignInputSession timedOut = signInputSessions.remove(player.getUniqueId());
            if (timedOut != null && player.isOnline()) {
                restoreVirtualSign(player, timedOut);
            }
        }, 20L * 30);

        signInputSessions.put(player.getUniqueId(), new SignInputSession(pos, signLocation, originalData, onSubmit, timeoutTask));

        if (!player.isOnline()) {
            return;
        }
        ServerGamePacketListenerImpl connection = ((CraftPlayer) player).getHandle().connection;
        connection.send(new ClientboundOpenSignEditorPacket(pos, true));
    }

    private void restoreVirtualSign(Player player, SignInputSession session) {
        player.sendBlockChange(session.location(), session.originalData());
    }

    private ServerPlayer getOrCreateServerPlayer(NpcData data) {
        String runtimeId = data.runtimeId();

        if (entityCache.containsKey(runtimeId)) {
            return entityCache.get(runtimeId);
        }

        MinecraftServer server = ((CraftServer) Bukkit.getServer()).getServer();
        ServerLevel world = ((CraftWorld) data.location().getWorld()).getHandle();

        PlayerProfile paperProfile = Bukkit.createProfile(UUID.randomUUID(), data.displayName());
        paperProfile.setProperty(new ProfileProperty("textures", data.texture(), data.signature()));
        GameProfile gameProfile = ((CraftPlayerProfile) paperProfile).getGameProfile();

//        String language, int viewDistance, ChatVisiblity chatVisibility, boolean chatColors, int modelCustomisation, HumanoidArm mainHand, boolean textFilteringEnabled, boolean allowsListing, ParticleStatus particleStatus

        ClientInformation defaultClientInfo = ClientInformation.createDefault();

        ClientInformation clientInfo = new ClientInformation(
                "en_us",
                10,
                defaultClientInfo.chatVisibility(),
                true,
                127,
                net.minecraft.world.entity.HumanoidArm.RIGHT,
                false,
                true
        );

        ServerPlayer npc = new ServerPlayer(server, world, gameProfile, clientInfo);

        entityCache.put(runtimeId, npc);

        return npc;
    }

    @Override
    public void injectPlayer(Player player) {
        ChannelPipeline pipeline = ((CraftPlayer) player).getHandle().connection.connection.channel.pipeline();

        if (pipeline.get(PIPELINE_HANDLER_NAME) != null) return;

        ChannelDuplexHandler handler = createChannelHandler(player);

        try {
            pipeline.addBefore("packet_handler", PIPELINE_HANDLER_NAME, handler);
        } catch (NoSuchElementException e) {
            pipeline.addLast(PIPELINE_HANDLER_NAME, handler);
        }
    }

    private ChannelDuplexHandler createChannelHandler(Player player) {
        return new ChannelDuplexHandler() {
            @Override
            public void channelRead(ChannelHandlerContext ctx, Object packet) throws Exception {
                if (packet instanceof ServerboundInteractPacket interactPacket) {
                    try {
                        int entityId = ENTITY_ID_FIELD.getInt(interactPacket);

                        Bukkit.getScheduler().runTask(plugin, () -> onClick.accept(entityId, player));
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                }

                if (packet instanceof ServerboundSignUpdatePacket signUpdatePacket) {
                    try {
                        SignInputSession session = signInputSessions.get(player.getUniqueId());
                        if (session != null) {
                            BlockPos packetPos = (BlockPos) SIGN_POS_FIELD.get(signUpdatePacket);
                            if (session.pos().equals(packetPos)) {
                                signInputSessions.remove(player.getUniqueId());
                                session.timeoutTask().cancel();
                                String[] lines = (String[]) SIGN_LINES_FIELD.get(signUpdatePacket);
                                String firstLine = lines != null && lines.length > 0 ? lines[0] : "";
                                Bukkit.getScheduler().runTask(plugin, () -> {
                                    if (!player.isOnline()) {
                                        return;
                                    }
                                    restoreVirtualSign(player, session);
                                    session.callback().accept(firstLine);
                                });
                                return;
                            }
                        }
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                }

                super.channelRead(ctx, packet);
            }
        };
    }

    @Override
    public void ejectPlayer(Player player) {
        SignInputSession session = signInputSessions.remove(player.getUniqueId());
        if (session != null) {
            session.timeoutTask().cancel();
        }

        ChannelPipeline pipeline = ((CraftPlayer) player).getHandle().connection.connection.channel.pipeline();
        if (pipeline.get(PIPELINE_HANDLER_NAME) != null) {
            pipeline.remove(PIPELINE_HANDLER_NAME);
        }
    }
}