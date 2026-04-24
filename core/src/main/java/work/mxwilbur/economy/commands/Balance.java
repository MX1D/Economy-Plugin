package work.mxwilbur.economy.commands;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import work.mxwilbur.economy.Economy;
import work.mxwilbur.economy.util.MoneyFormatter;

import java.util.ArrayList;
import java.util.List;

public class Balance implements CommandExecutor, TabCompleter {
    private static final String PERMISSION = "MXEconomy.Balance";

    private final Economy plugin;

    public Balance(Economy plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission(PERMISSION)) {
            sender.sendMessage(Component.text("You do not have permission to use this command.").color(NamedTextColor.RED));
            return true;
        }

        if (args.length < 1) {
            sender.sendMessage(Component.text("Usage: /balance <check|add|remove|set> [player] [amount]").color(NamedTextColor.RED));
            return true;
        }

        String sub = args[0].toLowerCase();
        return switch (sub) {
            case "check" -> handleCheck(sender, args);
            case "add" -> handleModify(sender, args, ModifyType.ADD);
            case "remove" -> handleModify(sender, args, ModifyType.REMOVE);
            case "set" -> handleModify(sender, args, ModifyType.SET);
            default -> {
                sender.sendMessage(Component.text("Usage: /balance <check|add|remove|set> [player] [amount]").color(NamedTextColor.RED));
                yield true;
            }
        };
    }

    private boolean handleCheck(CommandSender sender, String[] args) {
        Player target;
        if (args.length >= 2) {
            target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                sender.sendMessage(Component.text("That player is not online.").color(NamedTextColor.RED));
                return true;
            }
        } else if (sender instanceof Player player) {
            target = player;
        } else {
            sender.sendMessage(Component.text("Usage: /balance check <player>").color(NamedTextColor.RED));
            return true;
        }

        Player finalTarget = target;
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                double balance = plugin.getEconomyRepository().getBalance(finalTarget.getUniqueId());
                plugin.updateCache(finalTarget.getUniqueId(), balance);

                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (sender instanceof Player senderPlayer && senderPlayer.getUniqueId().equals(finalTarget.getUniqueId())) {
                        sender.sendMessage(Component.text("Your balance is " + MoneyFormatter.format(balance) + ".").color(NamedTextColor.GREEN));
                    } else {
                        sender.sendMessage(Component.text(finalTarget.getName() + "'s balance is " + MoneyFormatter.format(balance) + ".").color(NamedTextColor.GREEN));
                    }
                });
            } catch (Exception e) {
                Bukkit.getScheduler().runTask(plugin, () -> sender.sendMessage(Component.text("Failed to fetch balance.").color(NamedTextColor.RED)));
            }
        });

        return true;
    }

    private boolean handleModify(CommandSender sender, String[] args, ModifyType type) {
        if (args.length < 3) {
            sender.sendMessage(Component.text("Usage: /balance " + type.name().toLowerCase() + " <player> <amount>").color(NamedTextColor.RED));
            return true;
        }

        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage(Component.text("That player is not online.").color(NamedTextColor.RED));
            return true;
        }

        double amount;
        try {
            amount = parseAmount(args[2]);
        } catch (NumberFormatException e) {
            sender.sendMessage(Component.text("Amount must be a valid positive number.").color(NamedTextColor.RED));
            return true;
        }

        if (amount < 0) {
            sender.sendMessage(Component.text("Amount must be a valid positive number.").color(NamedTextColor.RED));
            return true;
        }

        Player finalTarget = target;
        double finalAmount = amount;
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                double current = plugin.getEconomyRepository().getBalance(finalTarget.getUniqueId());
                double updated;

                if (type == ModifyType.ADD) {
                    updated = current + finalAmount;
                } else if (type == ModifyType.REMOVE) {
                    updated = current - finalAmount;
                    if (updated < 0) {
                        Bukkit.getScheduler().runTask(plugin, () -> sender.sendMessage(Component.text("Cannot remove more than the player's balance.").color(NamedTextColor.RED)));
                        return;
                    }
                } else {
                    updated = finalAmount;
                }

                plugin.getEconomyRepository().setBalance(finalTarget.getUniqueId(), updated);
                plugin.updateCache(finalTarget.getUniqueId(), updated);
                plugin.publishBalanceUpdate(finalTarget.getUniqueId(), updated);

                Bukkit.getScheduler().runTask(plugin, () -> {
                    String action = switch (type) {
                        case ADD -> "added";
                        case REMOVE -> "removed";
                        case SET -> "set";
                    };

                    sender.sendMessage(Component.text("Successfully " + action + " balance for " + finalTarget.getName() + ". New balance: " + MoneyFormatter.format(updated) + ".")
                            .color(NamedTextColor.GREEN));

                    if (finalTarget.isOnline()) {
                        finalTarget.sendMessage(Component.text("Your balance is now " + MoneyFormatter.format(updated) + ".")
                                .color(NamedTextColor.YELLOW));
                    }
                });
            } catch (Exception e) {
                Bukkit.getScheduler().runTask(plugin, () -> sender.sendMessage(Component.text("Failed to update balance.").color(NamedTextColor.RED)));
            }
        });

        return true;
    }

    private double parseAmount(String raw) {
        String normalized = raw.replace("$", "").replace(",", "").trim();
        return Double.parseDouble(normalized);
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        List<String> completions = new ArrayList<>();

        if (args.length == 1) {
            completions.add("check");
            completions.add("add");
            completions.add("remove");
            completions.add("set");
            return completions;
        }

        if (args.length == 2) {
            String sub = args[0].toLowerCase();
            if (sub.equals("check") || sub.equals("add") || sub.equals("remove") || sub.equals("set")) {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    completions.add(player.getName());
                }
            }
            return completions;
        }

        return completions;
    }

    private enum ModifyType {
        ADD,
        REMOVE,
        SET
    }
}

