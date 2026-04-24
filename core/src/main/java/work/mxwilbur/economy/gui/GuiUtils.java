package work.mxwilbur.economy.gui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import work.mxwilbur.economy.util.MoneyFormatter;

import java.util.ArrayList;
import java.util.List;

public class GuiUtils {
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    public void fillEdges(Inventory inventory, Boolean splitInHalf) {
        ItemStack itemStack = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        ItemMeta itemMeta = itemStack.getItemMeta();
        itemMeta.setHideTooltip(true);
        itemStack.setItemMeta(itemMeta);
        for (int i = 0; i < inventory.getSize(); i++) {
            if (i < 9 || i > (inventory.getSize() - 10) || i % 9 == 0 || i % 9 == 8) {
                inventory.setItem(i, itemStack);
            }

            if (splitInHalf) {
                for (int j = 4; j < inventory.getSize(); j += 9) {
                    inventory.setItem(j, itemStack);
                }
            }
        }
    }

    public void createShopItem(Inventory inventory, int slot, Material material, double price, String configuredDisplayName, List<String> configuredLore) {
        ItemStack itemStack = new ItemStack(material);
        ItemMeta itemMeta = itemStack.getItemMeta();

        String fallbackDisplay = toTitleCase(material.name());
        String display = (configuredDisplayName != null && !configuredDisplayName.isBlank()) ? configuredDisplayName : fallbackDisplay;
        itemMeta.displayName(LEGACY.deserialize(display));

        List<Component> lore = new ArrayList<>();
        if (configuredLore != null && !configuredLore.isEmpty()) {
            for (String loreLine : configuredLore) {
                if (loreLine != null) {
                    String resolvedLore = loreLine
                            .replace("{price}", MoneyFormatter.format(price))
                            .replace("{price_plain}", MoneyFormatter.formatPlain(price));
                    lore.add(LEGACY.deserialize(resolvedLore));
                }
            }
        }

        if (lore.isEmpty()) {
            lore = List.of(Component.text("Price: " + MoneyFormatter.format(price)).color(NamedTextColor.GRAY));
        }

        itemMeta.lore(lore);
        itemStack.setItemMeta(itemMeta);
        inventory.setItem(slot, itemStack);
    }


    private String toTitleCase(String raw) {
        String[] parts = raw.toLowerCase(java.util.Locale.US).split("_");
        StringBuilder result = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            if (!result.isEmpty()) {
                result.append(' ');
            }
            result.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return result.isEmpty() ? raw : result.toString();
    }
}
