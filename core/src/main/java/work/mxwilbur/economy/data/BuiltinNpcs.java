package work.mxwilbur.economy.data;

import org.bukkit.configuration.ConfigurationSection;
import work.mxwilbur.economy.Economy;

import java.util.HashMap;
import java.util.Map;

public class BuiltinNpcs {
    private final Economy plugin;
    private final Map<String, NpcData> npcs;

    public BuiltinNpcs(Economy plugin) {
        this.plugin = plugin;
        this.npcs = new HashMap<>();

        loadNpcsFromConfig();
    }

    private void loadNpcsFromConfig() {
        ConfigurationSection storesSection = plugin.getConfig().getConfigurationSection("stores");
        ConfigurationSection npcsSection = plugin.getConfig().getConfigurationSection("other_npcs");

        if (storesSection == null || npcsSection == null) {
            plugin.getLogger().warning("No 'stores' or 'other_npcs' section found in config!");
            return;
        }

        for (ConfigurationSection section : new ConfigurationSection[]{storesSection, npcsSection}) {
            if (section == null) {
                continue;
            }

            for (String npcKey : section.getKeys(false)) {
                String pathPrefix = npcKey + ".skin.";
                String texture = section.getString(pathPrefix + "texture");
                String signature = section.getString(pathPrefix + "signature");
                String name = section.getString(npcKey + ".name");

                String displayName = name == null ? npcKey.substring(0, 1).toUpperCase() + npcKey.substring(1) : name;

                NpcData npcData = new NpcDataBuilder()
                        .setSpawnedId(null)
                        .setId(section.getName().equals("stores") ? "shop-" + npcKey : npcKey)
                        .setDisplayName(displayName)
                        .setLocation(null)
                        .setTexture(texture)
                        .setSignature(signature)
                        .setEntityId(null)
                        .createNpcData();

                npcs.put(npcKey, npcData);
            }
        }
    }

    public Map<String, NpcData> getNpcs() {
        return new HashMap<>(npcs);
    }
}