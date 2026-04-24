package work.mxwilbur.economy.commands;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import work.mxwilbur.economy.Economy;
import work.mxwilbur.economy.data.BuiltinNpcs;
import work.mxwilbur.economy.data.NpcData;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class NPC implements CommandExecutor, TabCompleter {
    private final Map<String, NpcData> npcList;
    private final Economy plugin;

    public NPC(Economy plugin) {
        this.plugin = plugin;
        this.npcList = new BuiltinNpcs(plugin).getNpcs();
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String s, @NotNull String @NotNull [] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command can only be run by a player.");
            return true;
        }

        if (!player.hasPermission("MXEconomy.NPC")) {
            player.sendMessage(Component.text("You do not have permission to use this command.").color(NamedTextColor.RED));
            return true;
        }

        if (args.length < 1) {
            return false;
        }

        String subCommand = args[0].toLowerCase();

        switch (subCommand) {
            case "spawn" -> {
                if (args.length < 2) {
                    player.sendMessage(Component.text("Usage: /npc spawn <type>").color(NamedTextColor.RED));
                    return true;
                }

                String npcName = args[1].toLowerCase();

                if (!npcList.containsKey(npcName)) {
                    player.sendMessage(Component.text("NPC type '" + npcName + "' does not exist in the config!").color(NamedTextColor.RED));
                    return true;
                }

                NpcData template = npcList.get(npcName);
                NpcData newNpc = new NpcData(template);
                newNpc.setLocation(player.getLocation());

                try {
                    int spawnedId = this.plugin.getNpcRepository().registerNpc(newNpc);
                    newNpc.setSpawnedId(spawnedId);
                } catch (SQLException e) {
                    player.sendMessage(Component.text("A database error occurred while spawning the NPC.").color(NamedTextColor.RED));
                    e.printStackTrace();
                    return true;
                }

                this.plugin.getPacketManager().loadNpc(newNpc);
                Component message = Component.text("NPC '" + template.displayName() + "' Spawned Successfully! ID: " + newNpc.spawnId()).color(NamedTextColor.GREEN);
                player.sendMessage(message);
                return true;
            }

            case "delete" -> {
                if (args.length < 2) {
                    player.sendMessage(Component.text("Usage: /npc delete <id>").color(NamedTextColor.RED));
                    return true;
                }

                try {
                    int npcId = Integer.parseInt(args[1]);
                    this.plugin.getPacketManager().unloadNpc(npcId);
                    this.plugin.getNpcRepository().deleteNpc(npcId);
                    player.sendMessage(Component.text("NPC " + npcId + " deleted.").color(NamedTextColor.GREEN));
                } catch (NumberFormatException e) {
                    player.sendMessage(Component.text("Invalid ID. Must be a number.").color(NamedTextColor.RED));
                } catch (SQLException e) {
                    player.sendMessage(Component.text("A database error occurred while deleting the NPC.").color(NamedTextColor.RED));
                    e.printStackTrace();
                }

                return true;
            }

            case "list" -> {
                try {
                    ArrayList<NpcData> npcList = this.plugin.getNpcRepository().listNpcs();

                    if (npcList.isEmpty()) {
                        player.sendMessage(Component.text("There are currently no spawned NPCs.").color(NamedTextColor.YELLOW));
                        return true;
                    }

                    npcList.forEach(npcData -> {
                        Component message = Component.text("[NPC INFO]")
                                .color(NamedTextColor.GREEN)
                                .append(
                                        Component.text("\nDisplay Name: ")
                                                .color(NamedTextColor.GREEN)
                                )
                                .append(
                                        Component.text(npcData.displayName())
                                                .color(NamedTextColor.RED)
                                )
                                .append(
                                        Component.text("\nSpawned ID: ")
                                                .color(NamedTextColor.GREEN)
                                )
                                .append(
                                        Component.text(String.valueOf(npcData.spawnId()))
                                                .color(NamedTextColor.RED)
                                )
                                .append(
                                        Component.text("\n[TELEPORT TO NPC]")
                                                .color(NamedTextColor.RED)
                                                .decorate(TextDecoration.BOLD)
                                                .clickEvent(ClickEvent.runCommand("/tp " + npcData.location().x() + " " + npcData.location().y() + " " + npcData.location().z()))
                                                .hoverEvent(HoverEvent.showText(Component.text("Click here to teleport to the NPC.")))
                                )
                                .append(
                                        Component.text("\n[DELETE NPC]")
                                                .color(NamedTextColor.RED)
                                                .decorate(TextDecoration.BOLD, TextDecoration.ITALIC)
                                                .clickEvent(ClickEvent.runCommand("/npc delete " + npcData.spawnId()))
                                                .hoverEvent(HoverEvent.showText(Component.text("Click here to delete the NPC.")))
                                );
                        player.sendMessage(message);
                    });
                } catch (SQLException e) {
                    player.sendMessage(Component.text("A database error occurred while listing the NPCs.").color(NamedTextColor.RED));
                    e.printStackTrace();
                }
                return true;
            }
        }

        return false;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        List<String> completions = new ArrayList<>();

        if (args.length == 1) {
            completions.add("spawn");
            completions.add("delete");
            completions.add("list");
        } else if (args.length == 2 && args[0].equalsIgnoreCase("spawn")) {
            completions.addAll(npcList.keySet());
        }

        return completions;
    }
}