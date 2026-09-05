package com.bgsoftware.superiorskyblock.module.reactor.listener;

import com.bgsoftware.superiorskyblock.SuperiorSkyblockPlugin;
import com.bgsoftware.superiorskyblock.api.SuperiorSkyblockAPI;
import com.bgsoftware.superiorskyblock.api.island.Island;
import com.bgsoftware.superiorskyblock.module.reactor.IslandReactor;
import com.bgsoftware.superiorskyblock.module.reactor.ReactorModule;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.metadata.FixedMetadataValue;

public class ReactorListener implements Listener {

    private final SuperiorSkyblockPlugin plugin;
    private final ReactorModule module;

    public ReactorListener(SuperiorSkyblockPlugin plugin, ReactorModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    /** Đặt block Lò Phản Ứng → đăng ký reactor */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        ItemStack item = event.getItemInHand();
        if (!ReactorModule.isReactorItem(item)) return;

        Player player = event.getPlayer();
        Island island = SuperiorSkyblockAPI.getGrid().getIslandAt(event.getBlock().getLocation());
        if (island == null) {
            player.sendMessage(ChatColor.RED + "\u2716 Ch\u1ec9 c\u00f3 th\u1ec3 \u0111\u1eb7t L\u00f2 Ph\u1ea3n \u1ee8ng tr\u00ean \u0111\u1ea3o c\u1ee7a b\u1ea1n!");
            event.setCancelled(true);
            return;
        }

        // Kiểm tra đảo của player
        com.bgsoftware.superiorskyblock.api.wrappers.SuperiorPlayer sp =
            SuperiorSkyblockAPI.getPlayer(player);
        if (!island.isMember(sp) && !island.getOwner().equals(sp)) {
            player.sendMessage(ChatColor.RED + "\u2716 \u0110\u00e2y kh\u00f4ng ph\u1ea3i \u0111\u1ea3o c\u1ee7a b\u1ea1n!");
            event.setCancelled(true);
            return;
        }

        // Kiểm tra giới hạn 1 Lò mỗi đảo
        if (module.getReactorManager().hasReactor(island.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "\u2716 \u0110\u1ea3o \u0111\u00e3 c\u00f3 L\u00f2 Ph\u1ea3n \u1ee8ng r\u1ed3i! M\u1ed7i \u0111\u1ea3o ch\u1ec9 \u0111\u01b0\u1ee3c \u0111\u1eb7t 1 c\u00e1i.");
            event.setCancelled(true);
            return;
        }

        // Đăng ký reactor
        Location loc = event.getBlock().getLocation();
        module.getReactorManager().placeReactor(island.getUniqueId(), loc);
        // Đánh dấu block
        event.getBlock().setMetadata(IslandReactor.REACTOR_META,
            new FixedMetadataValue(plugin, island.getUniqueId().toString()));

        player.sendMessage(ChatColor.GOLD + "\u26db L\u00f2 Ph\u1ea3n \u1ee8ng Elysium \u0111\u00e3 \u0111\u01b0\u1ee3c k\u00edch ho\u1ea1t! N\u00e9m v\u1eadt ph\u1ea9m v\u00e0o g\u1ea7n \u0111\u1ec3 quy \u0111\u1ed5i Ti\u1ebfng L\u1ef1c.");
    }

    /** Đập block Lò Phản Ứng → xóa reactor, rớt lại item */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        if (!block.hasMetadata(IslandReactor.REACTOR_META)) return;

        event.setCancelled(true); // Không cho đập bình thường
        Player player = event.getPlayer();

        Island island = SuperiorSkyblockAPI.getGrid().getIslandAt(block.getLocation());
        if (island == null) return;

        com.bgsoftware.superiorskyblock.api.wrappers.SuperiorPlayer sp =
            SuperiorSkyblockAPI.getPlayer(player);
        if (!island.isMember(sp) && !island.getOwner().equals(sp)) {
            player.sendMessage(ChatColor.RED + "\u2716 B\u1ea1n kh\u00f4ng c\u00f3 quy\u1ec1n ph\u00e1 L\u00f2 n\u00e0y.");
            return;
        }

        // Xóa reactor
        module.getReactorManager().removeReactor(island.getUniqueId());
        block.removeMetadata(IslandReactor.REACTOR_META, plugin);

        // Set block về air
        Material old = block.getType();
        block.setType(Material.AIR);

        // Rớt lại item Lò Phản Ứng
        block.getWorld().dropItemNaturally(block.getLocation().add(0.5, 0.5, 0.5),
            ReactorModule.createReactorItem());

        player.sendMessage(ChatColor.YELLOW + "\u26db L\u00f2 Ph\u1ea3n \u1ee8ng \u0111\u00e3 \u0111\u01b0\u1ee3c thu h\u1ed3i.");
    }

    /** Click vào Lò → mở GUI thông tin */
    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getClickedBlock() == null) return;
        Block block = event.getClickedBlock();
        if (!block.hasMetadata(IslandReactor.REACTOR_META)) return;

        event.setCancelled(true);
        Player player = event.getPlayer();

        Island island = SuperiorSkyblockAPI.getGrid().getIslandAt(block.getLocation());
        if (island == null) return;

        IslandReactor reactor = module.getReactorManager().getReactor(island.getUniqueId());
        if (reactor == null) return;

        reactor.openInfoMenu(player);
    }

    /** Đánh dấu item người chơi ném tay → không bị /is kho hút */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDrop(PlayerDropItemEvent event) {
        // Đánh dấu item này do player thủ công drop
        event.getItemDrop().setMetadata("player_dropped",
            new FixedMetadataValue(plugin, event.getPlayer().getUniqueId().toString()));
        // Đánh dấu ai ném (cho vacuum reactor đọc)
        event.getItemDrop().setMetadata("reactor_thrower",
            new FixedMetadataValue(plugin, event.getPlayer().getUniqueId().toString()));
    }

    /** Không cho entity khác nhặt item gần reactor */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player)) return;
        // Reactor vacuum sẽ xử lý, không cần làm gì thêm
    }
}
