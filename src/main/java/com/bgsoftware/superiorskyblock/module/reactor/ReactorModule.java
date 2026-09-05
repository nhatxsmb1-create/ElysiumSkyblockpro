package com.bgsoftware.superiorskyblock.module.reactor;

import com.bgsoftware.common.config.CommentedConfiguration;
import com.bgsoftware.superiorskyblock.SuperiorSkyblockPlugin;
import com.bgsoftware.superiorskyblock.api.commands.SuperiorCommand;
import com.bgsoftware.superiorskyblock.module.BuiltinModule;
import com.bgsoftware.superiorskyblock.module.IModuleConfiguration;
import com.bgsoftware.superiorskyblock.module.reactor.commands.CmdAdminGiveReactor;
import com.bgsoftware.superiorskyblock.module.reactor.listener.ReactorListener;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public class ReactorModule extends BuiltinModule<ReactorModule.Configuration> {

    private static ReactorModule instance;
    private ReactorManager reactorManager;

    public static final String REACTOR_ITEM_NAME = ChatColor.GOLD + "" + ChatColor.BOLD + "\u26db L\u00f2 Ph\u1ea3n \u1ee8ng Elysium";

    public ReactorModule() {
        super("reactor");
        instance = this;
    }

    public static ReactorModule get() { return instance; }

    @Override
    protected void onEnable(SuperiorSkyblockPlugin plugin) {
        this.reactorManager = new ReactorManager(plugin, this);
    }

    @Override
    protected void onDisable(SuperiorSkyblockPlugin plugin) {
        if (reactorManager != null) reactorManager.shutdownAll();
    }

    @Override
    protected void loadData(SuperiorSkyblockPlugin plugin) {
        if (reactorManager != null) reactorManager.loadAll();
    }

    @Override
    protected Listener[] getModuleListeners(SuperiorSkyblockPlugin plugin) {
        return new Listener[]{ new ReactorListener(plugin, this) };
    }

    @Override
    protected SuperiorCommand[] getSuperiorAdminCommands(SuperiorSkyblockPlugin plugin) {
        return new SuperiorCommand[]{ new CmdAdminGiveReactor(this) };
    }

    @Override
    protected SuperiorCommand[] getSuperiorCommands(SuperiorSkyblockPlugin plugin) {
        return new SuperiorCommand[0];
    }

    @Override
    protected Configuration createConfigFile(CommentedConfiguration config) {
        return new Configuration(config);
    }

    public ReactorManager getReactorManager() { return reactorManager; }
    public Configuration getConfig() { return getConfiguration(); }

    // ── Static item helpers ───────────────────────────────────
    public static ItemStack createReactorItem() {
        // Dùng FURNACE làm block vật lý của lò
        ItemStack item = new ItemStack(Material.FURNACE, 1);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(REACTOR_ITEM_NAME);
            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.DARK_GRAY + "" + ChatColor.STRIKETHROUGH + "                          ");
            lore.add(ChatColor.GRAY + "\u0110\u1eb7t xu\u1ed1ng \u0111\u1ea3o \u0111\u1ec3 k\u00edch ho\u1ea1t L\u00f2 Ph\u1ea3n \u1ee8ng.");
            lore.add(ChatColor.GRAY + "N\u00e9m v\u1eadt ph\u1ea9m v\u00e0o g\u1ea7n \u0111\u1ec3 quy \u0111\u1ed5i \u2192 " + ChatColor.YELLOW + "Ti\u1ebfng L\u1ef1c");
            lore.add("");
            lore.add(ChatColor.GOLD + "\u2022 " + ChatColor.GRAY + "M\u1ed7i \u0111\u1ea3o ch\u1ec9 \u0111\u01b0\u1ee3c \u0111\u1eb7t 1 l\u00f2");
            lore.add(ChatColor.GOLD + "\u2022 " + ChatColor.GRAY + "Ngh\u1ec1 " + ChatColor.AQUA + "Khai Ph\u00e1 Gi\u1ea3" + ChatColor.GRAY + " nh\u1eadn \u00d72 Ti\u1ebfng L\u1ef1c");
            lore.add(ChatColor.DARK_GRAY + "" + ChatColor.STRIKETHROUGH + "                          ");
            meta.setLore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }

    public static boolean isReactorItem(ItemStack item) {
        if (item == null || item.getType() == Material.AIR) return false;
        if (item.getType() != Material.FURNACE) return false;
        if (!item.hasItemMeta()) return false;
        ItemMeta meta = item.getItemMeta();
        return meta != null && meta.hasDisplayName() && REACTOR_ITEM_NAME.equals(meta.getDisplayName());
    }

    // ── Config ────────────────────────────────────────────────
    public static class Configuration implements IModuleConfiguration {
        private final CommentedConfiguration config;

        public Configuration(CommentedConfiguration config) { this.config = config; }

        @Override
        public boolean isEnabled() { return config.getBoolean("enabled", true); }

        public int getVacuumRadius()         { return config.getInt("vacuum-radius", 4); }
        public double getForgerMultiplier()  { return config.getDouble("forger-multiplier", 2.0); }
        public int getComboWindowTicks()     { return config.getInt("combo-window-ticks", 600); }
        public double getComboMultiplierStep(){ return config.getDouble("combo-step", 0.5); }
        public double getComboMax()          { return config.getDouble("combo-max", 3.0); }
        public double getItemValue(String materialName) {
            return config.getDouble("item-values." + materialName, 0.0);
        }
    }
}
