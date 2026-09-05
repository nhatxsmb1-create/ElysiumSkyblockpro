package com.bgsoftware.superiorskyblock.module.orestorage;

import com.bgsoftware.superiorskyblock.SuperiorSkyblockPlugin;
import com.bgsoftware.superiorskyblock.api.SuperiorSkyblockAPI;
import com.bgsoftware.superiorskyblock.api.island.Island;
import com.bgsoftware.superiorskyblock.api.wrappers.SuperiorPlayer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.math.BigInteger;
import java.util.HashSet;
import java.util.Set;

public class StorageListener implements Listener {

    private final SuperiorSkyblockPlugin plugin;
    private final OreStorageModule module;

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
     * CHỈ bắt drop từ ĐÀO BLOCK — không đụng đến item người chơi ném tay.
     * → Tránh xung đột với Lò Phản Ứng và các cơ chế ném đồ khác.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        org.bukkit.block.Block block = event.getBlock();

        Island island = SuperiorSkyblockAPI.getGrid().getIslandAt(block.getLocation());
        if (island == null) return;

        // Chỉ thành viên đảo mới được lưu vào kho
        SuperiorPlayer sp = SuperiorSkyblockAPI.getPlayer(player);
        if (!island.isMember(sp) && !island.isOwner(sp)) return;

        // Lấy drops (có tính Fortune)
        java.util.Collection<ItemStack> drops = block.getDrops(player.getInventory().getItemInHand());
        if (drops == null || drops.isEmpty()) return;

        boolean anyTracked = false;
        for (ItemStack drop : drops) {
            if (drop == null || drop.getType() == Material.AIR) continue;
            if (!TRACKABLE_MATERIALS.contains(drop.getType())) continue;
            // Bỏ qua item có tên/lore đặc biệt (vật phẩm sự kiện, v.v.)
            if (drop.hasItemMeta() && (drop.getItemMeta().hasDisplayName()
                    || drop.getItemMeta().hasLore())) continue;
            anyTracked = true;
            module.getStorageManager().addAmount(island.getUniqueId(), drop.getType(),
                    BigInteger.valueOf(drop.getAmount()));
        }

        // Chỉ hủy drop vật lý nếu có item được kho nhận
        if (anyTracked) event.setDropItems(false);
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
