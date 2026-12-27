package ru.xProtect.xxx;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.BanList;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

public class AuthManager implements Listener, CommandExecutor {

    private final AdminProtect plugin;
    private final Set<UUID> unauthenticated = new HashSet<>();
    private final Map<UUID, Integer> attempts = new HashMap<>();
    private final Map<UUID, Long> lastAttemptTime = new HashMap<>();
    private final Map<UUID, Integer> timeoutTasks = new HashMap<>();
    private final Map<String, String> adminPasswords = new HashMap<>();
    private final String prefix;
    private final int maxAttempts;
    private final int banDurationMinutes;
    private final int authTimeoutSeconds;
    private final int attemptCooldownSeconds;
    private final String banReason;
    private final boolean blindness;
    private final boolean invisibility;
    private final List<LogEntry> logs = new ArrayList<>();
    private final File logsFile;

    private final String msgAuthRequest;
    private final String msgWrongPin;
    private final String msgSuccessBroadcast;
    private final String msgBlockedCommand;
    private final String msgBlockedChat;
    private final String msgAuthTimeout;
    private final String msgCooldown;
    private final String msgAdminOnlineHeader;
    private final String msgAdminOnlineEntry;
    private final String msgNoAdminsOnline;
    private final String msgLogsHeader;
    private final String msgLogsEntry;
    private final String msgNoLogs;

    public AuthManager(AdminProtect plugin) {
        this.plugin = plugin;
        FileConfiguration config = plugin.getConfig();

        this.prefix = ChatColor.translateAlternateColorCodes('&',
                config.getString("prefix", "&8[&6AdminProtect&8]&r"));
        this.maxAttempts = config.getInt("max_attempts", 3);
        this.banDurationMinutes = config.getInt("ban_duration_minutes", 5);
        this.authTimeoutSeconds = config.getInt("auth_timeout_seconds", 60);
        this.attemptCooldownSeconds = config.getInt("attempt_cooldown_seconds", 5);

        List<Map<?, ?>> adminList = config.getMapList("admins");
        for (Map<?, ?> entry : adminList) {
            String name = (String) entry.get("name");
            String password = (String) entry.get("password");
            if (name != null && password != null) {
                adminPasswords.put(name.toLowerCase(), password);
            }
        }

        this.msgAuthRequest = loadMessage(config, "messages.auth_request",
                "Уважаемый, вы помечены с админ правами, введите свой админ пинкод через /pas");
        this.msgWrongPin = loadMessage(config, "messages.wrong_pin",
                "Уважаемый {player}, вы ввели админ пароль не верно, повторите попытку!");
        this.banReason = loadMessage(config, "messages.ban_reason",
                "Уважаемый, вы ввели не верно админ пинкод, ваша учетная запись заморожена на 5 минут! By Coins ЗАЩИТА");
        this.msgSuccessBroadcast = loadMessage(config, "messages.success_broadcast",
                "Уважаемый администратор {player} ввел свой пароль верно! Ip address: {ip}");
        this.msgBlockedCommand = loadMessage(config, "messages.blocked_command",
                "Вы должны сначала ввести пин-код. Используйте /pas <пин>");
        this.msgBlockedChat = loadMessage(config, "messages.blocked_chat",
                "Пожалуйста, введите пин-код цифрами в чат или используйте /pas <пин>");
        this.msgAuthTimeout = loadMessage(config, "messages.auth_timeout",
                "Время на ввод пароля истекло. Вы кикнуты.");
        this.msgCooldown = loadMessage(config, "messages.cooldown_message",
                "Подождите {seconds} сек. перед следующей попыткой.");
        this.msgAdminOnlineHeader = loadMessage(config, "messages.admin_online_header",
                "Онлайн администраторы:");
        this.msgAdminOnlineEntry = loadMessage(config, "messages.admin_online_entry",
                " - {player}");
        this.msgNoAdminsOnline = loadMessage(config, "messages.no_admins_online",
                "Нет администраторов в сети.");
        this.msgLogsHeader = loadMessage(config, "messages.logs_header",
                "История входов администраторов:");
        this.msgLogsEntry = loadMessage(config, "messages.logs_entry",
                "{player} - {time} - {ip} - {result} (попыток: {attempts})");
        this.msgNoLogs = loadMessage(config, "messages.no_logs",
                "История пуста.");

        this.blindness = config.getBoolean("effects.blindness", true);
        this.invisibility = config.getBoolean("effects.invisibility", true);

        logsFile = new File(plugin.getDataFolder(), "logs.yml");
        loadLogs();
    }

    private String loadMessage(FileConfiguration config, String path, String defaultMsg) {
        String raw = config.getString(path, defaultMsg);
        if (raw == null) raw = defaultMsg;
        raw = raw.replace("{prefix}", this.prefix);
        return ChatColor.translateAlternateColorCodes('&', raw);
    }

    private boolean isAdmin(String name) {
        return adminPasswords.containsKey(name.toLowerCase());
    }

    private void applyEffects(Player player) {
        if (blindness)
            player.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS,
                    Integer.MAX_VALUE, 0, false, false));
        if (invisibility)
            player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY,
                    Integer.MAX_VALUE, 0, false, false));
    }

    private void removeEffects(Player player) {
        player.removePotionEffect(PotionEffectType.BLINDNESS);
        player.removePotionEffect(PotionEffectType.INVISIBILITY);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (isAdmin(player.getName())) {
            UUID uuid = player.getUniqueId();
            unauthenticated.add(uuid);
            attempts.put(uuid, 0);
            applyEffects(player);
            player.sendMessage(msgAuthRequest);

            if (authTimeoutSeconds > 0) {
                int taskId = Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (unauthenticated.contains(uuid)) {
                        unauthenticated.remove(uuid);
                        attempts.remove(uuid);
                        lastAttemptTime.remove(uuid);
                        timeoutTasks.remove(uuid);
                        addLog(player.getName(), getIp(player), getTimeNow(), false, 0);
                        player.kickPlayer(msgAuthTimeout);
                    }
                }, authTimeoutSeconds * 20L).getTaskId();
                timeoutTasks.put(uuid, taskId);
            }
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        if (unauthenticated.contains(player.getUniqueId())) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> applyEffects(player), 1L);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        if (timeoutTasks.containsKey(uuid)) {
            Bukkit.getScheduler().cancelTask(timeoutTasks.remove(uuid));
        }
        unauthenticated.remove(uuid);
        attempts.remove(uuid);
        lastAttemptTime.remove(uuid);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (!unauthenticated.contains(player.getUniqueId())) return;

        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null) return;

        if (from.getBlockX() != to.getBlockX() ||
                from.getBlockY() != to.getBlockY() ||
                from.getBlockZ() != to.getBlockZ()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (!unauthenticated.contains(player.getUniqueId())) return;

        String cmd = event.getMessage().split(" ")[0].toLowerCase();
        if (cmd.equals("/pas") || cmd.equals("/login") || cmd.equals("/pin")) {
            return;
        }
        event.setCancelled(true);
        player.sendMessage(msgBlockedCommand);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        if (!unauthenticated.contains(player.getUniqueId())) return;

        String msg = event.getMessage().trim();
        if (msg.matches("\\d+")) {
            event.setCancelled(true);
            
            Bukkit.getScheduler().runTask(plugin, () -> handlePinAttempt(player, msg));
        } else {
            event.setCancelled(true);
            player.sendMessage(msgBlockedChat);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(prefix + " Эта команда только для игроков.");
            return true;
        }

        Player player = (Player) sender;
        String cmd = command.getName().toLowerCase();

        if (cmd.equals("pas") || cmd.equals("login") || cmd.equals("pin")) {
            if (!player.hasPermission("adminprotect.pas")) {
                player.sendMessage(prefix + " У вас нет прав для этой команды.");
                return true;
            }
            if (!unauthenticated.contains(player.getUniqueId())) {
                player.sendMessage(prefix + " Вы не обязаны проходить аутентификацию.");
                return true;
            }
            if (args.length == 0) {
                player.sendMessage(prefix + " Используйте: /" + label + " <пин-код>");
                return true;
            }
            
            handlePinAttempt(player, args[0]);
            return true;
        }

        if (cmd.equals("admins-online")) {
            if (!player.hasPermission("adminprotect.adminsonline")) {
                player.sendMessage(prefix + " У вас нет прав.");
                return true;
            }
            List<String> onlineAdmins = Bukkit.getOnlinePlayers().stream()
                    .filter(p -> isAdmin(p.getName()))
                    .map(Player::getName)
                    .collect(Collectors.toList());

            player.sendMessage(msgAdminOnlineHeader);
            if (onlineAdmins.isEmpty()) {
                player.sendMessage(msgNoAdminsOnline);
            } else {
                for (String name : onlineAdmins) {
                    player.sendMessage(msgAdminOnlineEntry.replace("{player}", name));
                }
            }
            return true;
        }

        if (cmd.equals("admins-logs")) {
            if (!player.hasPermission("adminprotect.adminslogs")) {
                player.sendMessage(prefix + " У вас нет прав.");
                return true;
            }
            player.sendMessage(msgLogsHeader);
            if (logs.isEmpty()) {
                player.sendMessage(msgNoLogs);
            } else {
                for (LogEntry entry : logs) {
                    String resultText = entry.isSuccess() ? "успешно" : "неудачно";
                    String entryMsg = msgLogsEntry
                            .replace("{player}", entry.getPlayerName())
                            .replace("{time}", entry.getTime())
                            .replace("{ip}", entry.getIp())
                            .replace("{result}", resultText)
                            .replace("{attempts}", String.valueOf(entry.getAttempts()));
                    player.sendMessage(entryMsg);
                }
            }
            return true;
        }

        return false;
    }

    private void handlePinAttempt(Player player, String inputPin) {
        UUID uuid = player.getUniqueId();
        if (!unauthenticated.contains(uuid)) return;

        
        if (attemptCooldownSeconds > 0) {
            long now = System.currentTimeMillis();
            if (lastAttemptTime.containsKey(uuid)) {
                long last = lastAttemptTime.get(uuid);
                long diff = now - last;
                long cooldownMs = attemptCooldownSeconds * 1000L;
                if (diff < cooldownMs) {
                    long secondsLeft = (cooldownMs - diff) / 1000L;
                    player.sendMessage(msgCooldown.replace("{seconds}", String.valueOf(secondsLeft)));
                    return;
                }
            }
            lastAttemptTime.put(uuid, now);
        }

        String expectedPassword = adminPasswords.get(player.getName().toLowerCase());
        if (expectedPassword == null) {
            unauthenticated.remove(uuid);
            attempts.remove(uuid);
            cancelTimeout(uuid);
            player.sendMessage(prefix + " Ошибка: для вашего аккаунта не задан пароль.");
            return;
        }

        if (inputPin.equals(expectedPassword)) {
            
            int tries = attempts.getOrDefault(uuid, 0) + 1;
            unauthenticated.remove(uuid);
            attempts.remove(uuid);
            lastAttemptTime.remove(uuid);
            cancelTimeout(uuid);
            removeEffects(player);

            String successMsg = msgSuccessBroadcast
                    .replace("{player}", player.getName())
                    .replace("{ip}", getIp(player));
            player.sendMessage(successMsg);

            addLog(player.getName(), getIp(player), getTimeNow(), true, tries);

            String broadcast = msgSuccessBroadcast
                    .replace("{player}", player.getName())
                    .replace("{ip}", getIp(player));
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (isAdmin(online.getName())) {
                    online.sendMessage(broadcast);
                }
            }
        } else {
            
            int tries = attempts.getOrDefault(uuid, 0) + 1;
            attempts.put(uuid, tries);
            if (tries >= maxAttempts) {
                
                unauthenticated.remove(uuid);
                attempts.remove(uuid);
                lastAttemptTime.remove(uuid);
                cancelTimeout(uuid);
                removeEffects(player);

                String reason = banReason;
                String playerName = player.getName();
                String ip = getIp(player);
                String time = getTimeNow();

                Bukkit.getBanList(BanList.Type.NAME).addBan(
                        playerName,
                        reason,
                        new Date(System.currentTimeMillis() + banDurationMinutes * 60 * 1000L),
                        null
                );
                addLog(playerName, ip, time, false, tries);
                player.kickPlayer(reason);
            } else {
                player.sendMessage(msgWrongPin.replace("{player}", player.getName()));
            }
        }
    }

    private void cancelTimeout(UUID uuid) {
        if (timeoutTasks.containsKey(uuid)) {
            Bukkit.getScheduler().cancelTask(timeoutTasks.remove(uuid));
        }
    }

    private void addLog(String playerName, String ip, String time, boolean success, int attempts) {
        LogEntry entry = new LogEntry(playerName, time, ip, success, attempts);
        logs.add(0, entry);
        if (logs.size() > 100) logs.remove(logs.size() - 1);
        saveLogs();
    }

    private String getIp(Player player) {
        return player.getAddress().getAddress().getHostAddress();
    }

    private String getTimeNow() {
        return new java.text.SimpleDateFormat("yy-MM-dd-HH-mm").format(new Date());
    }

    private void loadLogs() {
        if (!logsFile.exists()) return;
        YamlConfiguration logsConfig = YamlConfiguration.loadConfiguration(logsFile);
        List<Map<?, ?>> list = logsConfig.getMapList("logs");
        for (Map<?, ?> map : list) {
            String name = (String) map.get("name");
            String time = (String) map.get("time");
            String ip = (String) map.get("ip");
            if (name == null || time == null || ip == null) continue;
            boolean success = map.containsKey("success") ? (boolean) map.get("success") : true;
            int attempts = map.containsKey("attempts") ? (int) map.get("attempts") : 0;
            logs.add(new LogEntry(name, time, ip, success, attempts));
        }
    }

    public void saveLogs() {
        YamlConfiguration logsConfig = new YamlConfiguration();
        List<Map<String, Object>> serialized = new ArrayList<>();
        for (LogEntry entry : logs) {
            Map<String, Object> map = new HashMap<>();
            map.put("name", entry.getPlayerName());
            map.put("time", entry.getTime());
            map.put("ip", entry.getIp());
            map.put("success", entry.isSuccess());
            map.put("attempts", entry.getAttempts());
            serialized.add(map);
        }
        logsConfig.set("logs", serialized);
        try {
            logsConfig.save(logsFile);
        } catch (IOException e) {
            plugin.getLogger().warning("Не удалось сохранить логи: " + e.getMessage());
        }
    }
}
