package com.bitbybash.creativecore;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.lang.reflect.Method;
import java.text.SimpleDateFormat;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class CreativeCorePlugin extends JavaPlugin {
    private File dataFile;
    private FileConfiguration dataConfig;
    private final Map<UUID, PlayerMeta> playerMeta = new HashMap<UUID, PlayerMeta>();
    private final Map<UUID, TeleportRequest> teleportRequests = new HashMap<UUID, TeleportRequest>();
    private File reportLogFile;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        setupDataFile();
        loadPlayerData();
        createLogFile();
        registerCommands();
        registerListeners();
    }

    @Override
    public void onDisable() {
        savePlayerData();
        teleportRequests.clear();
        playerMeta.clear();
    }

    private void setupDataFile() {
        if (!getDataFolder().exists()) {
            getDataFolder().mkdirs();
        }
        dataFile = new File(getDataFolder(), "data.yml");
        if (!dataFile.exists()) {
            try {
                dataFile.createNewFile();
            } catch (IOException e) {
                getLogger().warning("Unable to create data.yml: " + e.getMessage());
            }
        }
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);
    }

    private void createLogFile() {
        File logs = new File(getDataFolder(), "logs");
        if (!logs.exists()) {
            logs.mkdirs();
        }
        reportLogFile = new File(logs, "reports.log");
        if (!reportLogFile.exists()) {
            try {
                reportLogFile.createNewFile();
            } catch (IOException e) {
                getLogger().warning("Unable to create reports.log: " + e.getMessage());
            }
        }
    }

    private void registerCommands() {
        if (getCommand("gamemode") != null) {
            getCommand("gamemode").setExecutor(new GamemodeCommand());
        }
        if (getCommand("help") != null) {
            getCommand("help").setExecutor(new HelpCommand());
        }
        getCommand("give").setExecutor(new GiveCommand());
        getCommand("summon").setExecutor(new SummonCommand());
        getCommand("time").setExecutor(new TimeCommand());
        getCommand("nick").setExecutor(new NickCommand());
        getCommand("chatcolor").setExecutor(new ChatColorCommand());
        getCommand("report").setExecutor(new ReportCommand());
        getCommand("tpa").setExecutor(new TpaCommand());
        getCommand("tpaccept").setExecutor(new TpAcceptCommand());
        getCommand("setspawn").setExecutor(new SetSpawnCommand());
        getCommand("spawn").setExecutor(new SpawnCommand());
        getCommand("clear").setExecutor(new ClearCommand());
    }

    private void registerListeners() {
        getServer().getPluginManager().registerEvents(new ChatListener(), this);
        getServer().getPluginManager().registerEvents(new DamageListener(), this);
        getServer().getPluginManager().registerEvents(new JoinListener(), this);
    }

    private void loadPlayerData() {
        if (dataConfig == null) {
            return;
        }
        for (String key : dataConfig.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(key);
                String nickname = dataConfig.getString(key + ".nickname", "");
                String chatColor = dataConfig.getString(key + ".chatColor", getConfig().getString("defaultChatColor", "&f"));
                playerMeta.put(uuid, new PlayerMeta(nickname, translateColor(chatColor)));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    private void savePlayerData() {
        if (dataConfig == null) {
            return;
        }
        dataConfig.options().copyDefaults(true);
        for (Map.Entry<UUID, PlayerMeta> entry : playerMeta.entrySet()) {
            String key = entry.getKey().toString();
            PlayerMeta meta = entry.getValue();
            dataConfig.set(key + ".nickname", meta.nickname);
            dataConfig.set(key + ".chatColor", meta.rawChatColor);
        }
        try {
            dataConfig.save(dataFile);
        } catch (IOException e) {
            getLogger().warning("Unable to save data.yml: " + e.getMessage());
        }
    }

    private PlayerMeta getPlayerMeta(UUID uuid) {
        PlayerMeta meta = playerMeta.get(uuid);
        if (meta == null) {
            meta = new PlayerMeta("", translateColor(getConfig().getString("defaultChatColor", "&f")));
            playerMeta.put(uuid, meta);
        }
        return meta;
    }

    private PlayerMeta getPlayerMeta(Player player) {
        return getPlayerMeta(player.getUniqueId());
    }

    private Location getSpawnLocation() {
        FileConfiguration cfg = getConfig();
        String worldName = cfg.getString("spawn.world", "world");
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            Collection<World> worlds = Bukkit.getWorlds();
            if (worlds.isEmpty()) {
                return null;
            }
            world = worlds.iterator().next();
        }
        double x = cfg.getDouble("spawn.x", world.getSpawnLocation().getX());
        double y = cfg.getDouble("spawn.y", world.getSpawnLocation().getY());
        double z = cfg.getDouble("spawn.z", world.getSpawnLocation().getZ());
        float yaw = (float) cfg.getDouble("spawn.yaw", 0.0);
        float pitch = (float) cfg.getDouble("spawn.pitch", 0.0);
        return new Location(world, x, y, z, yaw, pitch);
    }

    private void saveSpawnLocation(Location location) {
        getConfig().set("spawn.world", location.getWorld().getName());
        getConfig().set("spawn.x", location.getX());
        getConfig().set("spawn.y", location.getY());
        getConfig().set("spawn.z", location.getZ());
        getConfig().set("spawn.yaw", location.getYaw());
        getConfig().set("spawn.pitch", location.getPitch());
        saveConfig();
    }

    private void logReport(String playerName, String message) {
        if (reportLogFile == null) {
            return;
        }
        try (FileWriter writer = new FileWriter(reportLogFile, true)) {
            String date = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());
            writer.write("[" + date + "] " + playerName + ": " + message + System.lineSeparator());
        } catch (IOException e) {
            getLogger().warning("Unable to write report log: " + e.getMessage());
        }
    }

    private String translateColor(String text) {
        if (text == null) {
            return "";
        }
        return ChatColor.translateAlternateColorCodes('&', text);
    }

    private String getPrefix() {
        String prefix = getConfig().getString("messagePrefix", "&c[CreativeCore] ");
        return translateColor(prefix);
    }

    private void sendPluginMessage(CommandSender sender, String message) {
        sendPluginMessage(sender, getPrefix() + message);
    }

    private String stripColor(String text) {
        return ChatColor.stripColor(text);
    }

    private EntityType parseEntityType(String input) {
        if (input == null || input.isEmpty()) {
            return null;
        }
        input = input.toUpperCase().replace(' ', '_');
        try {
            return EntityType.valueOf(input);
        } catch (IllegalArgumentException ignored) {
        }
        for (EntityType type : EntityType.values()) {
            if (type.name().equalsIgnoreCase(input)) {
                return type;
            }
        }
        return null;
    }

    private class PlayerMeta {
        private String nickname;
        private String chatColor;
        private String rawChatColor;

        private PlayerMeta(String nickname, String chatColor) {
            this.nickname = nickname == null ? "" : nickname;
            this.chatColor = chatColor == null ? "" : chatColor;
            this.rawChatColor = chatColor == null ? "" : chatColor;
        }
    }

    private class TeleportRequest {
        private final UUID requester;
        private final long expiresAt;

        private TeleportRequest(UUID requester, long expiresAt) {
            this.requester = requester;
            this.expiresAt = expiresAt;
        }

        private boolean expired() {
            return System.currentTimeMillis() > expiresAt;
        }
    }

    private class GamemodeCommand implements CommandExecutor {
        @Override
        public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
            if (!(sender instanceof Player)) {
                sendPluginMessage(sender, "Only players can use this command.");
                return true;
            }
            if (args.length != 1) {
                sendPluginMessage(sender, ChatColor.RED + "Usage: /gm <survival|creative|adventure|spectator|0|1|2|3>");
                return true;
            }
            Player player = (Player) sender;
            String value = args[0].toLowerCase();
            switch (value) {
                case "0":
                case "survival":
                    player.setGameMode(org.bukkit.GameMode.SURVIVAL);
                    break;
                case "1":
                case "creative":
                    player.setGameMode(org.bukkit.GameMode.CREATIVE);
                    break;
                case "2":
                case "adventure":
                    player.setGameMode(org.bukkit.GameMode.ADVENTURE);
                    break;
                case "3":
                case "spectator":
                    player.setGameMode(org.bukkit.GameMode.SPECTATOR);
                    break;
                default:
                    sendPluginMessage(player, ChatColor.RED + "Invalid gamemode. Use survival, creative, adventure, spectator, 0, 1, 2 or 3.");
                    return true;
            }
            sendPluginMessage(player, ChatColor.GREEN + "Your gamemode has been updated.");
            return true;
        }
    }

    private class HelpCommand implements CommandExecutor {
        @Override
        public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
            sendPluginMessage(sender, ChatColor.GREEN + getConfig().getString("helpHeader", "CreativeCore Help"));
            sendPluginMessage(sender, ChatColor.YELLOW + "/gamemode <mode>" + ChatColor.WHITE + " - Change your own gamemode.");
            sendPluginMessage(sender, ChatColor.YELLOW + "/give <item> [amount]" + ChatColor.WHITE + " - Give yourself an item.");
            sendPluginMessage(sender, ChatColor.YELLOW + "/summon <entity>" + ChatColor.WHITE + " - Summon an entity at your position.");
            sendPluginMessage(sender, ChatColor.YELLOW + "/time <day|night|0|6000|12000|18000>" + ChatColor.WHITE + " - Set time in your world.");
            sendPluginMessage(sender, ChatColor.YELLOW + "/nick <name>" + ChatColor.WHITE + " - Set your nickname with color codes.");
            sendPluginMessage(sender, ChatColor.YELLOW + "/chatcolor <codes>" + ChatColor.WHITE + " - Set your chat color.");
            sendPluginMessage(sender, ChatColor.YELLOW + "/report <message>" + ChatColor.WHITE + " - Log a report for operators.");
            sendPluginMessage(sender, ChatColor.YELLOW + "/tpa <player>" + ChatColor.WHITE + " - Request teleport to another player.");
            sendPluginMessage(sender, ChatColor.YELLOW + "/tpaccept" + ChatColor.WHITE + " - Accept a pending teleport request.");
            sendPluginMessage(sender, ChatColor.YELLOW + "/setspawn" + ChatColor.WHITE + " - Set the server spawn location (OP only).");
            sendPluginMessage(sender, ChatColor.YELLOW + "/spawn" + ChatColor.WHITE + " - Teleport to server spawn.");
            sendPluginMessage(sender, ChatColor.YELLOW + "/clear" + ChatColor.WHITE + " - Clear your own inventory.");
            String contact = getConfig().getString("serverContact", "").trim();
            if (!contact.isEmpty()) {
                sendPluginMessage(sender, ChatColor.AQUA + "Server Contact: " + ChatColor.WHITE + contact);
            }
            return true;
        }
    }

    private class GiveCommand implements CommandExecutor {
        @Override
        public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
            if (!(sender instanceof Player)) {
                sendPluginMessage(sender, "Only players can use this command.");
                return true;
            }
            if (args.length < 1) {
                sendPluginMessage(sender, ChatColor.RED + "Usage: /give <item> [amount]");
                return true;
            }
            Player player = (Player) sender;
            String materialName = args[0];
            int amount = 1;
            if (args.length >= 2) {
                try {
                    amount = Math.max(1, Integer.parseInt(args[1]));
                } catch (NumberFormatException ignored) {
                    sendPluginMessage(sender, ChatColor.RED + "Amount must be a number.");
                    return true;
                }
            }
            Material material = Material.matchMaterial(materialName);
            if (material == null) {
                material = Material.getMaterial(materialName.toUpperCase());
            }
            if (material == null) {
                sendPluginMessage(sender, ChatColor.RED + "Could not find item: " + materialName);
                return true;
            }
            ItemStack item = new ItemStack(material, amount);
            Map<Integer, ItemStack> leftovers = player.getInventory().addItem(item);
            if (!leftovers.isEmpty()) {
                for (ItemStack leftover : leftovers.values()) {
                    if (leftover != null && leftover.getAmount() > 0) {
                        player.getWorld().dropItemNaturally(player.getLocation(), leftover);
                    }
                }
                sendPluginMessage(player, ChatColor.YELLOW + "Your inventory was full; extra items were dropped at your feet.");
            }
            sendPluginMessage(player, ChatColor.GREEN + "You received " + amount + " " + material.name() + ".");
            return true;
        }
    }

    private class SummonCommand implements CommandExecutor {
        @Override
        public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
            if (!(sender instanceof Player)) {
                sendPluginMessage(sender, "Only players can use this command.");
                return true;
            }
            if (args.length != 1) {
                sendPluginMessage(sender, ChatColor.RED + "Usage: /summon <entity>");
                return true;
            }
            Player player = (Player) sender;
            EntityType type = parseEntityType(args[0]);
            if (type == null) {
                sendPluginMessage(sender, ChatColor.RED + "Unknown entity type: " + args[0]);
                return true;
            }
            try {
                player.getWorld().spawnEntity(player.getLocation(), type);
                sendPluginMessage(player, ChatColor.GREEN + "Summoned " + type.name() + " at your position.");
            } catch (Exception e) {
                sendPluginMessage(player, ChatColor.RED + "Unable to summon that entity." );
            }
            return true;
        }
    }

    private class TimeCommand implements CommandExecutor {
        @Override
        public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
            if (!(sender instanceof Player)) {
                sendPluginMessage(sender, "Only players can use this command.");
                return true;
            }
            if (args.length != 1) {
                sendPluginMessage(sender, ChatColor.RED + "Usage: /time <day|night|0|6000|12000|18000>");
                return true;
            }
            Player player = (Player) sender;
            World world = player.getWorld();
            String input = args[0].toLowerCase();
            long time;
            switch (input) {
                case "day":
                    time = 1000L;
                    break;
                case "night":
                    time = 13000L;
                    break;
                default:
                    try {
                        time = Long.parseLong(args[0]);
                    } catch (NumberFormatException e) {
                        sendPluginMessage(player, ChatColor.RED + "Invalid time value.");
                        return true;
                    }
            }
            world.setTime(time);
            sendPluginMessage(player, ChatColor.GREEN + "Time set to " + args[0] + " in your world.");
            return true;
        }
    }

    private class NickCommand implements CommandExecutor {
        @Override
        public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
            if (!(sender instanceof Player)) {
                sendPluginMessage(sender, "Only players can use this command.");
                return true;
            }
            if (args.length < 1) {
                sendPluginMessage(sender, ChatColor.RED + "Usage: /nick <name>");
                return true;
            }
            Player player = (Player) sender;
            String nickname = joinArgs(args, " ");
            nickname = translateColor(nickname);
            PlayerMeta meta = getPlayerMeta(player);
            meta.nickname = nickname;
            updatePlayerNames(player, nickname);
            sendPluginMessage(player, ChatColor.GREEN + "Your nickname has been set.");
            return true;
        }
    }

    private class ChatColorCommand implements CommandExecutor {
        @Override
        public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
            if (!(sender instanceof Player)) {
                sendPluginMessage(sender, "Only players can use this command.");
                return true;
            }
            if (args.length < 1) {
                sendPluginMessage(sender, ChatColor.RED + "Usage: /chatcolor <color codes>");
                return true;
            }
            Player player = (Player) sender;
            String rawColor = joinArgs(args, " ");
            String chatColor = translateColor(rawColor);
            PlayerMeta meta = getPlayerMeta(player);
            meta.chatColor = chatColor;
            meta.rawChatColor = rawColor;
            sendPluginMessage(player, ChatColor.GREEN + "Your chat color has been updated.");
            return true;
        }
    }

    private class ReportCommand implements CommandExecutor {
        @Override
        public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
            if (!(sender instanceof Player)) {
                sendPluginMessage(sender, "Only players can use this command.");
                return true;
            }
            if (args.length < 1) {
                sendPluginMessage(sender, ChatColor.RED + "Usage: /report <message>");
                return true;
            }
            Player player = (Player) sender;
            String message = joinArgs(args, " ");
            logReport(player.getName(), message);
            sendPluginMessage(player, ChatColor.GREEN + "Your report has been logged and can be reviewed by operators.");
            return true;
        }
    }

    private class TpaCommand implements CommandExecutor {
        @Override
        public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
            if (!(sender instanceof Player)) {
                sendPluginMessage(sender, "Only players can use this command.");
                return true;
            }
            if (args.length != 1) {
                sendPluginMessage(sender, ChatColor.RED + "Usage: /tpa <player>");
                return true;
            }
            Player player = (Player) sender;
            Player target = Bukkit.getPlayerExact(args[0]);
            if (target == null || !target.isOnline()) {
                sendPluginMessage(player, ChatColor.RED + "Player not found.");
                return true;
            }
            if (target.equals(player)) {
                sendPluginMessage(player, ChatColor.RED + "You cannot request teleport to yourself.");
                return true;
            }
            teleportRequests.put(target.getUniqueId(), new TeleportRequest(player.getUniqueId(), System.currentTimeMillis() + 60000L));
            sendPluginMessage(player, ChatColor.GREEN + "Teleport request sent to " + target.getName() + ".");
            sendPluginMessage(target, ChatColor.AQUA + player.getName() + " wants to teleport to you. Use /tpaccept to accept.");
            return true;
        }
    }

    private class TpAcceptCommand implements CommandExecutor {
        @Override
        public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
            if (!(sender instanceof Player)) {
                sendPluginMessage(sender, "Only players can use this command.");
                return true;
            }
            Player player = (Player) sender;
            TeleportRequest request = teleportRequests.get(player.getUniqueId());
            if (request == null || request.expired()) {
                teleportRequests.remove(player.getUniqueId());
                sendPluginMessage(player, ChatColor.RED + "You have no pending teleport requests.");
                return true;
            }
            Player requester = Bukkit.getPlayer(request.requester);
            if (requester == null || !requester.isOnline()) {
                teleportRequests.remove(player.getUniqueId());
                sendPluginMessage(player, ChatColor.RED + "The player who requested teleport is no longer online.");
                return true;
            }
            requester.teleport(player.getLocation());
            sendPluginMessage(requester, ChatColor.GREEN + "Teleport request accepted. You have been teleported to " + player.getName() + ".");
            sendPluginMessage(player, ChatColor.GREEN + "Teleport request accepted.");
            teleportRequests.remove(player.getUniqueId());
            return true;
        }
    }

    private class SetSpawnCommand implements CommandExecutor {
        @Override
        public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
            if (!(sender instanceof Player)) {
                sendPluginMessage(sender, "Only players can use this command.");
                return true;
            }
            Player player = (Player) sender;
            if (!player.isOp() && !player.hasPermission("creativecore.setspawn")) {
                sendPluginMessage(player, ChatColor.RED + "Only operators can use this command.");
                return true;
            }
            saveSpawnLocation(player.getLocation());
            sendPluginMessage(player, ChatColor.GREEN + "Spawn location has been updated.");
            return true;
        }
    }

    private class SpawnCommand implements CommandExecutor {
        @Override
        public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
            if (!(sender instanceof Player)) {
                sendPluginMessage(sender, "Only players can use this command.");
                return true;
            }
            Player player = (Player) sender;
            Location spawn = getSpawnLocation();
            if (spawn == null) {
                sendPluginMessage(player, ChatColor.RED + "Spawn is not configured.");
                return true;
            }
            player.teleport(spawn);
            sendPluginMessage(player, ChatColor.GREEN + "Teleported to spawn.");
            return true;
        }
    }

    private class ClearCommand implements CommandExecutor {
        @Override
        public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
            if (!(sender instanceof Player)) {
                sendPluginMessage(sender, "Only players can use this command.");
                return true;
            }
            Player player = (Player) sender;
            player.getInventory().clear();
            try {
                Method offHandMethod = player.getInventory().getClass().getMethod("setItemInOffHand", ItemStack.class);
                offHandMethod.invoke(player.getInventory(), new Object[] { null });
            } catch (Exception ignored) {
            }
            sendPluginMessage(player, ChatColor.GREEN + "Your inventory has been cleared.");
            return true;
        }
    }

    private class ChatListener implements Listener {
        @EventHandler
        public void onAsyncPlayerChat(AsyncPlayerChatEvent event) {
            Player player = event.getPlayer();
            PlayerMeta meta = getPlayerMeta(player);
            String displayName = meta.nickname.isEmpty() ? player.getName() : meta.nickname;
            String cleanName = ChatColor.stripColor(displayName);
            if (cleanName.length() > 16) {
                cleanName = cleanName.substring(0, 16);
            }
            event.setFormat(displayName + ChatColor.RESET + ": " + meta.chatColor + "%2$s");
            event.setMessage(translateColor(event.getMessage()));
        }
    }

    private class DamageListener implements Listener {
        @EventHandler
        public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
            if (!(event.getEntity() instanceof Player)) {
                return;
            }
            Player victim = (Player) event.getEntity();
            Player damager = getPlayerDamager(event.getDamager());
            if (damager == null) {
                return;
            }
            if (!getConfig().getBoolean("antiPvp", true)) {
                return;
            }
            Location spawn = getSpawnLocation();
            if (spawn == null || !victim.getWorld().equals(spawn.getWorld()) || !damager.getWorld().equals(spawn.getWorld())) {
                return;
            }
            int radius = getConfig().getInt("spawnRadius", 20);
            if (victim.getLocation().distance(spawn) <= radius && damager.getLocation().distance(spawn) <= radius) {
                event.setCancelled(true);
                sendPluginMessage(damager, ChatColor.YELLOW + "PvP is disabled in spawn protection.");
            }
        }
    }

    private class JoinListener implements Listener {
        @EventHandler
        public void onPlayerJoin(PlayerJoinEvent event) {
            Player player = event.getPlayer();
            PlayerMeta meta = getPlayerMeta(player);
            if (!meta.nickname.isEmpty()) {
                updatePlayerNames(player, meta.nickname);
            }
        }
    }

    private Player getPlayerDamager(org.bukkit.entity.Entity source) {
        if (source instanceof Player) {
            return (Player) source;
        }
        if (source instanceof Projectile) {
            org.bukkit.entity.Projectile projectile = (Projectile) source;
            if (projectile.getShooter() instanceof Player) {
                return (Player) projectile.getShooter();
            }
        }
        return null;
    }

    private void updatePlayerNames(Player player, String nickname) {
        player.setDisplayName(nickname);
        try {
            String listName = nickname;
            if (listName == null || listName.isEmpty()) {
                listName = player.getName();
            }
            listName = stripColor(listName);
            if (listName.length() > 16) {
                listName = listName.substring(0, 16);
            }
            player.setPlayerListName(listName);
        } catch (Exception ignored) {
        }
    }

    private String joinArgs(String[] args, String separator) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < args.length; i++) {
            if (i > 0) {
                builder.append(separator);
            }
            builder.append(args[i]);
        }
        return builder.toString();
    }
}
