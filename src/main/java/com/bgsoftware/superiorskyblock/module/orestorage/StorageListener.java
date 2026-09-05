package com.bgsoftware.superiorskyblock.module.orestorage;

import com.bgsoftware.superiorskyblock.SuperiorSkyblockPlugin;
import com.bgsoftware.superiorskyblock.api.SuperiorSkyblockAPI;
import com.bgsoftware.superiorskyblock.api.island.Island;
import com.bgsoftware.superiorskyblock.api.wrappers.SuperiorPlayer;
import org.bukkit.Material;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.metadata.FixedMetadataValue;

import java.math.BigInteger;
import java.util.HashSet;
import java.util.Set;

public class StorageListener implements Listener {

    private final SuperiorSkyblockPlugin plugin;
    private final OreStorageModule module;

    private static final String PLAYER_DROP_META = "kho_player_dropped";

    public static final Set<Material> TRACKABLE_MATERIALS = new HashSet<>();

    static {
        String[] matNames = {
            "COBBLESTONE", "STONE", "GRAVEL", "SAND",
            "COAL", "DIAMOND", "EMERALD",
            "LAPIS_LAZULI", "REDSTONE", "OBSIDIAN",
            "IRON_INGOT", "GOLD_INGOT",
            "IRON_BLOCK", "GOLD_BLOCK", "DIAMOND_BLOCK", "EMERALD_BLOCK",
            "COAL_BLOCK", "LAPIS_BLOCK", "REDSTONE_BLOCK",
            "HAY_BLOCK", "MELON", "PUMPKIN",
            "COAL_ORE", "IRON_ORE", "GOLD_ORE", "DIAMOND_ORE",
            "EMERALD_ORE", "LAPIS_ORE", "REDSTONE_ORE",
            "DEEPSLATE_COAL_ORE", "DEEPSLATE_IRON_ORE", "DEEPSLATE_GOLD_ORE",
            "DEEPSLATE_DIAMOND_ORE", "DEEPSLATE_EMERALD_ORE",
            "DEEPSLATE_LAPIS_ORE", "DEEPSLATE_REDSTONE_ORE",
            "NETHER_QUARTZ_ORE", "NETHER_GOLD_ORE", "ANCIENT_DEBRIS",
            "WHEAT", "CARROT", "POTATO", "SUGAR_CANE", "NETHER_WART",
            "CACTUS", "RAW_IRON", "RAW_GOLD", "RAW_COPPER", "COPPER_INGOT",
            "AMETHYST_SHARD", "NETHER_QUARTZ"
        };
        for (String name : matNames) {
            Material mat = Material.matchMaterial(name);
            if (mat != null) TRACKABLE_MATERIALS.add(mat);
        }
    }

    public StorageListener(SuperiorSkyblockPlugin plugin, OreStorageModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    /**
     * Đánh dấu item do người chơi THỦ CÔNG ném ra.
     * → ItemSpawnEvent sẽ bỏ qua những item này, tránh xung đột với Lò Phản Ứng.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDrop(PlayerDropItemEvent event) {
        event.getItemDrop().setMetadata(PLAYER_DROP_META,
            new FixedMetadataValue(plugin, true));
    }

    /**
     * CHỈ hút item từ ĐÀO BLOCK vào kho.
     * Item do người chơi ném tay (có metadata PLAYER_DROP_META) bị bỏ qua.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onItemSpawn(ItemSpawnEvent event) {
        Item item = event.getEntity();

        // Bỏ qua item người chơi ném tay
        if (item.hasMetadata(PLAYER_DROP_META)) return;

        ItemStack stack = item.getItemStack();
        if (!TRACKABLE_MATERIALS.contains(stack.getType())) return;

        // Bỏ qua item có tên/lore đặc biệt (vật phẩm sự kiện, v.v.)
        if (stack.hasItemMeta() && (stack.getItemMeta().hasDisplayName()
                || stack.getItemMeta().hasLore())) return;

        Island island = SuperiorSkyblockAPI.getGrid().getIslandAt(item.getLocation());
        if (island == null) return;

        // Hút vào kho
        module.getStorageManager().addAmount(island.getUniqueId(), stack.getType(),
                BigInteger.valueOf(stack.getAmount()));
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onInventoryClick(InventoryClickEvent event) {
        InventoryHolder holder = event.getInventory().getHolder();
        if (!(holder instanceof OreStorageMenu)) return;
        event.setCancelled(true);
        if (event.getClickedInventory() == null) return;
        if (!(event.getClickedInventory().getHolder() instanceof OreStorageMenu)) return;
        ((OreStorageMenu) holder).handleClick(
                (Player) event.getWhoClicked(),
                event.getSlot(),
                event.getClick(),
                event.getCurrentItem()
        );
    }
}
