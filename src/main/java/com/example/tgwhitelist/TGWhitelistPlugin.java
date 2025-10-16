package com.example.tgwhitelist;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public final class TGWhitelistPlugin extends JavaPlugin implements Listener {
    private final Set<UUID> whitelistedUuids = new HashSet<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadWhitelistFromConfig();
        Bukkit.getPluginManager().registerEvents(this, this);
        startReminderTask();
        getCommand("tgwhitelist").setExecutor((sender, command, label, args) -> {
            if (!sender.hasPermission("tgwhitelist.admin")) {
                sender.sendMessage("§cНедостаточно прав.");
                return true;
            }
            if (args.length == 0) {
                sender.sendMessage("§e/tgwhitelist <add|remove|list|reload> [player]");
                return true;
            }
            switch (args[0].toLowerCase()) {
                case "add": {
                    if (args.length < 2) {
                        sender.sendMessage("§cУкажите игрока: /tgwhitelist add <player>");
                        return true;
                    }
                    OfflinePlayer target = Bukkit.getOfflinePlayerIfCached(args[1]);
                    if (target == null) {
                        // try resolve, may trigger lookup
                        target = Bukkit.getOfflinePlayer(args[1]);
                    }
                    if (target.getUniqueId() == null) {
                        sender.sendMessage("§cНе удалось найти игрока: " + args[1]);
                        return true;
                    }
                    boolean added = whitelistedUuids.add(target.getUniqueId());
                    if (added) {
                        persistWhitelistToConfig();
                        sender.sendMessage("§aДобавлен в белый список: " + target.getName());
                        if (getConfig().getBoolean("notifyChanges", true)) {
                            Bukkit.broadcast("§a[Whitelist] Добавлен: " + target.getName(), "tgwhitelist.admin");
                        }
                        Player online = target.getPlayer();
                        if (online != null) {
                            online.setGameMode(GameMode.SURVIVAL);
                        }
                    } else {
                        sender.sendMessage("§eИгрок уже в белом списке: " + target.getName());
                    }
                    return true;
                }
                case "remove": {
                    if (args.length < 2) {
                        sender.sendMessage("§cУкажите игрока: /tgwhitelist remove <player>");
                        return true;
                    }
                    OfflinePlayer target = Bukkit.getOfflinePlayerIfCached(args[1]);
                    if (target == null) {
                        target = Bukkit.getOfflinePlayer(args[1]);
                    }
                    if (target.getUniqueId() == null) {
                        sender.sendMessage("§cНе удалось найти игрока: " + args[1]);
                        return true;
                    }
                    boolean removed = whitelistedUuids.remove(target.getUniqueId());
                    if (removed) {
                        persistWhitelistToConfig();
                        sender.sendMessage("§aУдален из белого списка: " + target.getName());
                        if (getConfig().getBoolean("notifyChanges", true)) {
                            Bukkit.broadcast("§c[Whitelist] Удален: " + target.getName(), "tgwhitelist.admin");
                        }
                        Player online = target.getPlayer();
                        if (online != null) {
                            online.setGameMode(GameMode.SPECTATOR);
                        }
                    } else {
                        sender.sendMessage("§eИгрока нет в белом списке: " + target.getName());
                    }
                    return true;
                }
                case "list": {
                    if (whitelistedUuids.isEmpty()) {
                        sender.sendMessage("§eБелый список пуст.");
                        return true;
                    }
                    String names = whitelistedUuids.stream()
                            .map(Bukkit::getOfflinePlayer)
                            .map(OfflinePlayer::getName)
                            .collect(Collectors.joining(", "));
                    sender.sendMessage("§aВ белом списке: §f" + names);
                    return true;
                }
                case "reload": {
                    reloadConfig();
                    loadWhitelistFromConfig();
                    sender.sendMessage("§aКонфиг перезагружен.");
                    return true;
                }
                default:
                    sender.sendMessage("§e/tgwhitelist <add|remove|list|reload> [player]");
                    return true;
            }
        });
    }

    @Override
    public void onDisable() {
        // nothing
    }

    private void loadWhitelistFromConfig() {
        whitelistedUuids.clear();
        FileConfiguration cfg = getConfig();
        // Support names in config; resolve to UUIDs if online/cache
        for (String name : cfg.getStringList("whitelist")) {
            OfflinePlayer p = Bukkit.getOfflinePlayerIfCached(name);
            if (p == null) {
                p = Bukkit.getOfflinePlayer(name);
            }
            if (p.getUniqueId() != null) {
                whitelistedUuids.add(p.getUniqueId());
            }
        }
        // Replace list with normalized names to keep config tidy
        persistWhitelistToConfig();
    }

    private void persistWhitelistToConfig() {
        FileConfiguration cfg = getConfig();
        java.util.List<String> names = whitelistedUuids.stream()
                .map(Bukkit::getOfflinePlayer)
                .map(p -> p.getName() == null ? p.getUniqueId().toString() : p.getName())
                .collect(Collectors.toList());
        cfg.set("whitelist", names);
        saveConfig();
    }

    private boolean isWhitelisted(Player player) {
        return whitelistedUuids.contains(player.getUniqueId());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (!isWhitelisted(player)) {
            player.setGameMode(GameMode.SPECTATOR);
            String msg = getConfig().getString("joinMessage", "");
            if (!msg.isEmpty()) {
                player.sendMessage(msg);
            }
        } else if (player.getGameMode() == GameMode.SPECTATOR) {
            player.setGameMode(GameMode.SURVIVAL);
        }
    }

    @EventHandler
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        if (!isWhitelisted(player)) {
            event.setCancelled(true);
            String msg = getConfig().getString("chatBlockedMessage", "");
            if (!msg.isEmpty()) {
                player.sendMessage(msg);
            }
        }
    }

    @EventHandler
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        String message = event.getMessage();
        // Allow admins to use the admin command even if not whitelisted
        if (message.toLowerCase().startsWith("/tgwhitelist") && player.hasPermission("tgwhitelist.admin")) {
            return;
        }
        if (!isWhitelisted(player)) {
            event.setCancelled(true);
            String msg = getConfig().getString("commandBlockedMessage", "");
            if (!msg.isEmpty()) {
                player.sendMessage(msg);
            }
        }
    }

    private void startReminderTask() {
        int minutes = Math.max(1, getConfig().getInt("reminderIntervalMinutes", 5));
        long periodTicks = minutes * 60L * 20L;
        String reminder = getConfig().getString("reminderMessage", "");
        if (reminder.isEmpty()) return;
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (!isWhitelisted(p)) {
                    p.sendMessage(reminder);
                }
            }
        }, periodTicks, periodTicks);
    }
}
