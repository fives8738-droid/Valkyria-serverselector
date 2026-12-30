package gg.valkyria.selector;

import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.*;
import java.lang.reflect.Method;
import java.util.*;

public final class ServerSelector extends JavaPlugin implements Listener, CommandExecutor {
    private static final String CHANNEL = "BungeeCord";
    private static final String USE = "valkyria.serverselector.use";
    private static final String ADMIN = "valkyria.serverselector.admin";
    private final Map<String, Destination> destinations = new LinkedHashMap<>();
    private final Set<String> holograms = new HashSet<>();
    private Listener citizensListener;
    private Class<?> dhApi;
    private NamespacedKey clockKey;
    private int menuSize, closeSlot;

    private record Destination(String id, int slot, int npcId, ConfigurationSection settings) {}

    private static final class Menu implements InventoryHolder {
        private final Map<Integer, String> slots = new HashMap<>();
        private final int closeSlot;
        private Inventory inventory;
        Menu(int closeSlot) { this.closeSlot = closeSlot; }
        @Override public Inventory getInventory() { return inventory; }
    }

    @Override public void onEnable() {
        saveDefaultConfig();
        clockKey = new NamespacedKey(this, "selector_clock");
        getServer().getMessenger().registerOutgoingPluginChannel(this, CHANNEL);
        getServer().getPluginManager().registerEvents(this, this);
        Objects.requireNonNull(getCommand("serverselector")).setExecutor(this);
        loadSettings();
        getServer().getScheduler().runTask(this, () -> {
            refreshIntegrations();
            for (Player p : Bukkit.getOnlinePlayers()) giveClock(p);
        });
    }

    @Override public void onDisable() {
        clearIntegrations();
        getServer().getMessenger().unregisterOutgoingPluginChannel(this, CHANNEL);
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof Menu) p.closeInventory();
        }
    }

    private void loadSettings() {
        destinations.clear();
        menuSize = Math.max(1, Math.min(6, getConfig().getInt("gui.rows", 3))) * 9;
        closeSlot = getConfig().getInt("gui.close.slot", menuSize - 5);
        if (closeSlot < menuSize - 9 || closeSlot >= menuSize) closeSlot = menuSize - 5;
        Set<Integer> usedSlots = new HashSet<>();
        Set<Integer> npcIds = new HashSet<>();
        ConfigurationSection entries = getConfig().getConfigurationSection("servers");
        if (entries == null) return;
        for (String id : entries.getKeys(false)) {
            ConfigurationSection s = entries.getConfigurationSection(id);
            if (s == null || !s.getBoolean("enabled", true)) continue;
            if (!id.matches("[A-Za-z0-9_-]+") || id.equalsIgnoreCase("hub") || id.equalsIgnoreCase("lobby")) {
                getLogger().warning("Ignoring invalid or hub destination: " + id); continue;
            }
            int slot = s.getInt("slot", -1);
            if (slot < 0 || slot >= menuSize || slot == closeSlot || !usedSlots.add(slot)) {
                getLogger().warning("Ignoring invalid or duplicate GUI slot for " + id); continue;
            }
            int npc = s.getInt("npc-id", -1);
            if (npc >= 0 && !npcIds.add(npc)) {
                getLogger().warning("Duplicate NPC ID for " + id + "; NPC binding ignored."); npc = -1;
            }
            destinations.put(id, new Destination(id, slot, npc, s));
        }
    }

    @SuppressWarnings("deprecation")
    private String color(String s) {
        return ChatColor.translateAlternateColorCodes('&', s == null ? "" : s);
    }
    private void message(CommandSender sender, String key, String fallback, String server) {
        sender.sendMessage(color(getConfig().getString("messages.prefix", "") +
            getConfig().getString("messages." + key, fallback).replace("{server}", server)));
    }
    private boolean allowed(Player p) {
        if (p.hasPermission(USE)) return true;
        message(p, "no-permission", "&cNo permission.", "");
        return false;
    }

    @SuppressWarnings("deprecation")
    private ItemStack item(ConfigurationSection s, Material fallback, String defaultName) {
        Material material = Material.matchMaterial(s == null ? fallback.name() : s.getString("material", fallback.name()));
        if (material == null || material.isAir() || !material.isItem()) material = fallback;
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(color(s == null ? defaultName : s.getString("name", defaultName)));
            if (s != null) meta.setLore(s.getStringList("lore").stream().map(this::color).toList());
            stack.setItemMeta(meta);
        }
        return stack;
    }
    private ItemStack clock() {
        ItemStack stack = item(getConfig().getConfigurationSection("selector"), Material.CLOCK, "&eServer Selector");
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(clockKey, PersistentDataType.BYTE, (byte) 1);
            stack.setItemMeta(meta);
        }
        return stack;
    }
    private boolean isClock(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(clockKey, PersistentDataType.BYTE);
    }
    private void giveClock(Player p) {
        if (!getConfig().getBoolean("selector.give-on-join", true) || !p.hasPermission(USE)) return;
        for (ItemStack item : p.getInventory().getContents()) if (isClock(item)) return;
        int slot = Math.max(0, Math.min(8, getConfig().getInt("selector.hotbar-slot", 4)));
        ItemStack old = p.getInventory().getItem(slot);
        if (old == null || old.getType().isAir()) p.getInventory().setItem(slot, clock());
        else if (!p.getInventory().addItem(clock()).isEmpty())
            message(p, "inventory-full", "&cInventory full. Use /selector.", "");
    }

    @EventHandler public void join(PlayerJoinEvent e) { giveClock(e.getPlayer()); }
    @EventHandler public void respawn(PlayerRespawnEvent e) {
        Bukkit.getScheduler().runTask(this, () -> { if (e.getPlayer().isOnline()) giveClock(e.getPlayer()); });
    }
    @EventHandler public void interact(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || !isClock(e.getItem())) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        e.setCancelled(true);
        if (allowed(e.getPlayer())) open(e.getPlayer());
    }
    @SuppressWarnings("deprecation")
    private void open(Player p) {
        Menu menu = new Menu(closeSlot);
        menu.inventory = Bukkit.createInventory(menu, menuSize, color(getConfig().getString("gui.title", "&8Select a Server")));
        for (Destination d : destinations.values()) {
            menu.slots.put(d.slot(), d.id());
            menu.inventory.setItem(d.slot(), item(d.settings(), Material.COMPASS, d.id()));
        }
        menu.inventory.setItem(closeSlot, item(getConfig().getConfigurationSection("gui.close"), Material.BARRIER, "&cClose"));
        p.openInventory(menu.inventory);
    }
    @EventHandler public void click(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Menu menu)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getRawSlot() < 0 || e.getRawSlot() >= menu.inventory.getSize() || !e.isLeftClick() && !e.isRightClick()) return;
        if (e.getRawSlot() == menu.closeSlot) {
            Bukkit.getScheduler().runTask(this, () -> { p.closeInventory(); }); return;
        }
        String id = menu.slots.get(e.getRawSlot());
        if (id != null) Bukkit.getScheduler().runTask(this, () -> {
            if (p.isOnline() && p.getOpenInventory().getTopInventory().getHolder() == menu) {
                p.closeInventory(); connect(p, id);
            }
        });
    }
    @EventHandler public void drag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true);
    }

    private void connect(Player p, String id) {
        if (!allowed(p)) return;
        if (!destinations.containsKey(id)) {
            message(p, "unavailable", "&cUnavailable.", id); return;
        }
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (DataOutputStream out = new DataOutputStream(bytes)) {
                out.writeUTF("Connect"); out.writeUTF(id);
            }
            p.sendPluginMessage(this, CHANNEL, bytes.toByteArray());
            message(p, "connecting", "&7Connecting to &e{server}&7...", id);
        } catch (IOException | RuntimeException ex) {
            getLogger().warning("Transfer request failed: " + ex.getMessage());
            message(p, "unavailable", "&cUnavailable.", id);
        }
    }

    private void clearIntegrations() {
        if (citizensListener != null) {
            HandlerList.unregisterAll(citizensListener); citizensListener = null;
        }
        if (dhApi != null) {
            for (String name : holograms) {
                try { dhApi.getMethod("removeHologram", String.class).invoke(null, name); }
                catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
                    getLogger().warning("Could not remove hologram " + name + ": " + ex.getMessage());
                }
            }
        }
        holograms.clear(); dhApi = null;
    }
    private void refreshIntegrations() {
        clearIntegrations();
        Plugin citizens = getServer().getPluginManager().getPlugin("Citizens");
        if (getConfig().getBoolean("integrations.citizens", true)) {
            if (citizens != null && citizens.isEnabled()) setupCitizens(citizens);
            else getLogger().info("Citizens unavailable; NPC selection disabled.");
        }
        Plugin dh = getServer().getPluginManager().getPlugin("DecentHolograms");
        if (getConfig().getBoolean("integrations.decent-holograms", true)) {
            if (dh != null && dh.isEnabled()) setupHolograms(dh);
            else getLogger().info("DecentHolograms unavailable; holograms disabled.");
        }
    }
    private void setupCitizens(Plugin plugin) {
        try {
            ClassLoader loader = plugin.getClass().getClassLoader();
            Class<? extends Event> event = Class.forName("net.citizensnpcs.api.event.NPCRightClickEvent", true, loader).asSubclass(Event.class);
            Method getNPC = event.getMethod("getNPC");
            Method getClicker = event.getMethod("getClicker");
            Method getId = Class.forName("net.citizensnpcs.api.npc.NPC", true, loader).getMethod("getId");
            citizensListener = new Listener() {};
            getServer().getPluginManager().registerEvent(event, citizensListener, EventPriority.NORMAL, (listener, e) -> {
                try {
                    int id = ((Number) getId.invoke(getNPC.invoke(e))).intValue();
                    Player p = (Player) getClicker.invoke(e);
                    for (Destination d : destinations.values()) {
                        if (d.npcId() >= 0 && d.npcId() == id) { connect(p, d.id()); break; }
                    }
                } catch (ReflectiveOperationException | RuntimeException ex) {
                    throw new EventException(ex);
                }
            }, this, true);
            getLogger().info("Citizens integration enabled.");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            getLogger().warning("Citizens integration unavailable: " + ex.getMessage());
        }
    }
    private void setupHolograms(Plugin plugin) {
        try {
            dhApi = Class.forName("eu.decentsoftware.holograms.api.DHAPI", true, plugin.getClass().getClassLoader());
            Method create = dhApi.getMethod("createHologram", String.class, Location.class, boolean.class, List.class);
            Method get = dhApi.getMethod("getHologram", String.class);
            dhApi.getMethod("removeHologram", String.class);
            for (Destination d : destinations.values()) {
                ConfigurationSection s = d.settings().getConfigurationSection("hologram");
                if (s == null || !s.getBoolean("enabled", true)) continue;
                String worldName = s.getString("world", "");
                if (worldName.isBlank()) continue;
                World world = Bukkit.getWorld(worldName);
                if (world == null) { getLogger().warning("Hologram world not loaded: " + worldName); continue; }
                String name = "valkyria_selector_" + d.id().toLowerCase(Locale.ROOT);
                if (get.invoke(null, name) != null) { getLogger().warning("Hologram name already in use: " + name); continue; }
                List<String> lines = s.getStringList("lines").stream().map(this::color).toList();
                if (lines.isEmpty()) continue;
                try {
                    create.invoke(null, name, new Location(world, s.getDouble("x"), s.getDouble("y"), s.getDouble("z")), false, lines);
                    holograms.add(name);
                } catch (ReflectiveOperationException | RuntimeException ex) {
                    getLogger().warning("Could not create hologram for " + d.id() + ": " + ex.getMessage());
                }
            }
            getLogger().info("DecentHolograms integration enabled.");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            getLogger().warning("DecentHolograms integration unavailable: " + ex.getMessage());
        }
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (sender instanceof Player p && allowed(p)) open(p);
            else if (!(sender instanceof Player)) sender.sendMessage("Use /vss reload, bindnpc or sethologram.");
            return true;
        }
        if (!sender.hasPermission(ADMIN)) { message(sender, "no-permission", "&cNo permission.", ""); return true; }
        if (args[0].equalsIgnoreCase("reload") && args.length == 1) {
            for (Player p : Bukkit.getOnlinePlayers()) if (p.getOpenInventory().getTopInventory().getHolder() instanceof Menu) p.closeInventory();
            reloadConfig(); loadSettings(); refreshIntegrations();
            message(sender, "reloaded", "&aReloaded.", ""); return true;
        }
        if (args.length >= 2 && args[1].matches("[A-Za-z0-9_-]+") && getConfig().isConfigurationSection("servers." + args[1])) {
            String path = "servers." + args[1];
            if (args[0].equalsIgnoreCase("bindnpc") && args.length == 3) {
                try {
                    int id = Integer.parseInt(args[2]);
                    if (id < -1) throw new NumberFormatException();
                    if (id >= 0) {
                        ConfigurationSection servers = getConfig().getConfigurationSection("servers");
                        for (String key : servers.getKeys(false)) {
                            if (!key.equals(args[1]) && servers.getInt(key + ".npc-id", -1) == id) {
                                sender.sendMessage(color("&cThat NPC is already bound to " + key)); return true;
                            }
                        }
                    }
                    getConfig().set(path + ".npc-id", id); saveConfig(); loadSettings();
                    sender.sendMessage(color("&aNPC binding saved.")); return true;
                } catch (NumberFormatException e) { sender.sendMessage(color("&cUse a valid NPC ID or -1.")); return true; }
            }
            if (args[0].equalsIgnoreCase("sethologram") && args.length == 2 && sender instanceof Player p) {
                Location loc = p.getLocation().add(0, 2.3, 0);
                getConfig().set(path + ".hologram.world", loc.getWorld().getName());
                getConfig().set(path + ".hologram.x", loc.getX());
                getConfig().set(path + ".hologram.y", loc.getY());
                getConfig().set(path + ".hologram.z", loc.getZ());
                saveConfig(); loadSettings(); refreshIntegrations();
                sender.sendMessage(color("&aHologram location saved.")); return true;
            }
        }
        sender.sendMessage(color("&e/vss reload | /vss bindnpc <server> <id|-1> | /vss sethologram <server>"));
        return true;
    }
}
