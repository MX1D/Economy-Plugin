package work.mxwilbur.economy.data;

import org.bukkit.Location;

public class NpcData {
    private int spawnedId;
    private final String id;
    private final String displayName;
    private Location location;
    private final String texture;
    private final String signature;
    private int entityId;

    public NpcData(Integer spawnedId, String id, String displayName, Location location, String texture, String signature, Integer entityId) {
        this.spawnedId = (spawnedId != null) ? spawnedId : -1;
        this.id = id;
        this.displayName = displayName;
        this.location = location;
        this.texture = texture;
        this.signature = signature;
        this.entityId = (entityId != null) ? entityId : -1;
    }

    public NpcData(NpcData source) {
        this.spawnedId = 0;
        this.id = source.id;
        this.displayName = source.displayName;
        this.location = source.location != null ? source.location.clone() : null;
        this.texture = source.texture;
        this.signature = source.signature;
        this.entityId = 0;
    }

    public void setLocation(Location location) { this.location = location; }
    public void setSpawnedId(int spawnedId) { this.spawnedId = spawnedId; }
    public void setEntityId(int entityId) { this.entityId = entityId; }

    public int spawnId() { return spawnedId; }
    public String id() { return id; }
    public String displayName() { return displayName; }
    public Location location() { return location; }
    public String texture() { return texture; }
    public String signature() { return signature; }
    public int entityId() { return entityId; }
    public String runtimeId() { return id + "-" + spawnedId; }
}