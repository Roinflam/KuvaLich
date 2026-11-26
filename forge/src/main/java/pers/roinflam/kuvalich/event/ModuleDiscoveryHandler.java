package pers.roinflam.kuvalich.event;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import pers.roinflam.kuvalich.bus.event.PlayerTickEvent;
import pers.roinflam.kuvalich.bus.event.PlayerEvent;
import pers.roinflam.kuvalich.bus.event.ItemEntityPickupEvent;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.base.item.AbstractWeaponModule;
import pers.roinflam.kuvalich.base.item.AbstractModule;
import pers.roinflam.kuvalich.base.item.AbstractWarframeModule;
import pers.roinflam.kuvalich.capability.RequiemCard;
import pers.roinflam.kuvalich.item.module.weapon.*;
import pers.roinflam.kuvalich.item.module.warframe.*;
import pers.roinflam.kuvalich.network.packet.ModuleDiscoveryPacket;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.platform.KuvaPlayerData;

/**
 * 模组发现记录事件处理器
 * Module Discovery Event Handler
 *
 * 四条发现路径，覆盖所有获取场景：
 *
 * 1. 玩家捡起模组时（PlayerEvent.ItemPickupEvent，拾取**成功之后**才触发）
 * 2. 玩家登录时扫描背包补录 + 同步客户端
 * 3. 模组揭示时（ModuleLevelHelper.applyRevealLevel 手动调用）
 * 4. 每5秒定期扫描背包（兜底）
 *
 * 发现记录键格式从纯 type 升级为 type:rarityOrder，
 *    同一 type 不同品质的模组独立记录。
 */
@EventBusSubscriber
public class ModuleDiscoveryHandler {

    /** 定期扫描间隔（tick），100 = 5秒 / Periodic scan interval (ticks), 100 = 5 seconds */
    private static final int SCAN_INTERVAL = 100;

    /**
     * 路径1：玩家<b>成功</b>捡起物品时检测
     * Path 1: Detect after a successful item pickup
     *
     * <p>这里原先用的是 {@code EntityItemPickupEvent} —— 那是**拾取前**的事件。
     * {@code ItemEntity.playerTouch} 里的顺序是：
     * 先发 {@code EntityItemPickupEvent}，再 {@code Inventory.add}，
     * add 成功了才发 {@code PlayerEvent.ItemPickupEvent}。</p>
     *
     * <p>用前一个事件的后果是：背包满的时候玩家踩在一个捡不起来的掉落物上，
     * 每次碰撞都触发一次拾取前事件 —— 发现记下了、图鉴亮了，
     * 但 add 从头到尾就没成功过，东西还躺在地上。
     * <b>解锁了一张自己根本没拿到的卡。</b></p>
     *
     * <p>换成拾取后事件就只有真拿到才会走到这里，
     * {@code getStack()} 给的正是实际进了背包的那份拷贝。</p>
     */
    @SubscribeEvent(order = 1)
    public static void onItemPickup(ItemEntityPickupEvent.Post event) {
        if (event.getEntity().level().isClientSide) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        tryDiscoverSingle(player, event.getStack());
    }

    /**
     * 路径2：玩家登录时扫描背包 + 同步
     * Path 2: Scan inventory on login + sync
     */
    @SubscribeEvent(order = 7)
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity().level().isClientSide) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        // 延迟1tick确保就绪 / Delay 1 tick
        player.getServer().execute(() -> {
            scanInventory(player);
            ModuleDiscoveryPacket.syncToPlayer(player);
            LogUtil.debug("已向玩家 " + player.getName().getString() + " 同步模组发现记录");
        });
    }

    /**
     * 路径4：定期背包扫描（兜底）
     */
    @SubscribeEvent(order = 4)
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity().level().isClientSide) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.tickCount % SCAN_INTERVAL != 0) return;

        boolean anyNew = scanInventory(player);
        if (anyNew) {
            ModuleDiscoveryPacket.syncToPlayer(player);
        }
    }

    /**
     * 玩家退出时清理客户端缓存
     */
    @SubscribeEvent(order = 13)
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity().level().isClientSide) {
            ModuleDiscoveryPacket.clearClientCache();
        }
    }

    // ==================== 内部方法 / Internal Methods ====================

    /**
     * 扫描玩家背包中所有模组并补录发现记录
     *
     * @param player 目标玩家
     * @return 是否有新发现
     */
    private static boolean scanInventory(ServerPlayer player) {
        boolean[] anyNew = {false};
        RequiemCard requiemCard = KuvaPlayerData.get().card(player);
        if (requiemCard != null) {
            Inventory inv = player.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack stack = inv.getItem(i);
                if (stack.isEmpty()) continue;
                if (!(stack.getItem() instanceof AbstractWeaponModule) &&
                        !(stack.getItem() instanceof AbstractWarframeModule)) continue;
                if (AbstractModule.isRandom(stack)) continue;
                // 使用组合键 / Use compound key
                String discoveryKey = buildDiscoveryKey(stack);
                if (discoveryKey.isEmpty()) continue;
                if (requiemCard.discoverModule(discoveryKey)) {
                    anyNew[0] = true;
                }
            }
        }
        return anyNew[0];
    }

    /**
     * 尝试记录单个物品的模组发现
     *
     * @param player 目标玩家
     * @param stack  物品栈
     */
    public static void tryDiscoverSingle(ServerPlayer player, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        if (!(stack.getItem() instanceof AbstractWeaponModule) &&
                !(stack.getItem() instanceof AbstractWarframeModule)) return;
        if (AbstractModule.isRandom(stack)) return;
        // 使用组合键 / Use compound key
        String discoveryKey = buildDiscoveryKey(stack);
        if (discoveryKey.isEmpty()) return;

        boolean isNew = ModuleDiscoveryPacket.discoverAndSync(player, discoveryKey);
        if (isNew) {
            LogUtil.debugEvent("模组发现", player.getName().getString(), "key: " + discoveryKey);
        }
    }

    // ==================== 组合键工具方法 / Compound Key Utilities ====================

    /**
     * 根据物品栈构建发现记录组合键
     * Build discovery compound key from ItemStack
     *
     * 格式：type:rarityOrder（如 "fury:1"、"fury:3"）
     * Format: type:rarityOrder (e.g. "fury:1", "fury:3")
     *
     * @param stack 模组物品栈
     * @return 组合键，构建失败返回空字符串
     */
    public static String buildDiscoveryKey(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";
        String type = AbstractModule.getType(stack);
        if (type == null || type.isEmpty()) return "";
        int rarity = getRarityOrder(stack);
        if (rarity < 0) return type; // 未知品质兜底：使用纯type / Unknown rarity fallback
        return type + ":" + rarity;
    }

    /**
     * 根据 type 和 rarityOrder 构建发现记录组合键
     * Build discovery compound key from type and rarityOrder
     *
     * @param type        模组type标识
     * @param rarityOrder 品质序号（0~3）
     * @return 组合键
     */
    public static String buildDiscoveryKey(String type, int rarityOrder) {
        if (type == null || type.isEmpty()) return "";
        return type + ":" + rarityOrder;
    }

    /**
     * 根据物品类型判断品质序号
     * Determine rarity order from item class
     *
     * @param stack 模组物品栈
     * @return 品质序号（0=铜 1=银 2=金 3=Prime/裂罅），未知返回-1
     */
    public static int getRarityOrder(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return -1;
        Item item = stack.getItem();
        // 武器模组 / Weapon modules
        if (item instanceof WeaponRivenModule) return 3;
        if (item instanceof WeaponPrimeModule) return 3;
        if (item instanceof WeaponRareModule) return 2;
        if (item instanceof WeaponUncommonModule) return 1;
        if (item instanceof WeaponCommonModule) return 0;
        // 战甲模组 / Warframe modules
        if (item instanceof WarframeRivenModule) return 3;
        if (item instanceof WarframePrimeModule) return 3;
        if (item instanceof WarframeRareModule) return 2;
        if (item instanceof WarframeUncommonModule) return 1;
        if (item instanceof WarframeCommonModule) return 0;
        return -1;
    }
}
