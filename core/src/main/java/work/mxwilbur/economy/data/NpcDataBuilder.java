package work.mxwilbur.economy.data;

import org.bukkit.Location;

public class NpcDataBuilder {
    private Integer spawnedId;
    private String id;
    private String displayName;
    private Location location;
    private String texture;
    private String signature;
    private Integer entityId;

    public NpcDataBuilder setSpawnedId(Integer spawnedId) {
        this.spawnedId = spawnedId;
        return this;
    }

    public NpcDataBuilder setId(String id) {
        this.id = id;
        return this;
    }

    public NpcDataBuilder setDisplayName(String displayName) {
        this.displayName = displayName;
        return this;
    }

    public NpcDataBuilder setLocation(Location location) {
        this.location = location;
        return this;
    }

    public NpcDataBuilder setTexture(String texture) {
        this.texture = texture;
        return this;
    }

    public NpcDataBuilder setSignature(String signature) {
        this.signature = signature;
        return this;
    }

    public NpcDataBuilder setEntityId(Integer entityId) {
        this.entityId = entityId;
        return this;
    }

    public NpcData createNpcData() {
        return new NpcData(spawnedId, id, displayName, location, texture, signature, entityId);
    }
}