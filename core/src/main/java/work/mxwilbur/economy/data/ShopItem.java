package work.mxwilbur.economy.data;

import org.bukkit.Material;

import java.util.List;

public record ShopItem(String id, Material material, double price, String materialName, String displayName, List<String> lore) {
    public ShopItem(String id, String material, double price, String displayName, List<String> lore) {
        this(id, Material.matchMaterial(material), price, material, displayName, lore);
    }

    public ShopItem(String id, String material, double price) {
        this(id, material, price, null, List.of());
    }
}
