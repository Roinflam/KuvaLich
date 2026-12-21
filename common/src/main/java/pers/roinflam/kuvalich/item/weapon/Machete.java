package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Saddleable;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.horse.AbstractChestedHorse;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.level.block.state.BlockState;
import pers.roinflam.kuvalich.base.item.AbstractKuvaWeapon;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.LivingDeathEvent;
import pers.roinflam.kuvalich.bus.event.LivingDropsEvent;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.utils.AttributesUtil;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;
import pers.roinflam.kuvalich.utils.RandomUtil;
import pers.roinflam.kuvalich.utils.WeaponEventUtil;

import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import javax.annotation.Nonnull;

/**
 * 砍刀
 * Machete
 */
@EventBusSubscriber
public class Machete extends AbstractKuvaWeapon {
    private static final Map<LivingEntity, Snapshot> CARRIED = Collections.synchronizedMap(new WeakHashMap<>());

    // 死亡和掉落在同一刻；被取消的死亡（图腾、倒地保护）留下的快照到下次掉落时已过期，不能拿来翻倍。
    private record Snapshot(int tick, Set<Item> items) {
    }

    public Machete(@Nonnull Item.Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack getBaseAttribute(ItemStack itemStack) {
        double damage = RandomUtil.percentageChance(95) ? 1.0 : RandomUtil.getInt(80, 120) / 100.0;
        return setBaseWeaponAttribute(itemStack, damage, 0.10, 1.5, 0.15);
    }

    static boolean strike(MeleeHit hit) {
        if (!hit.halfHealth()) return false;
        hit.bonus(0.5F);
        return true;
    }

    @SubscribeEvent(receiveCanceled = true)
    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide) return;
        CARRIED.remove(entity);
        if (!(event.getSource().getEntity() instanceof Player player)) return;
        if (!(entity instanceof Animal || entity instanceof Monster) || !couldChangeDimensions(entity)) return;
        ItemStack weapon = WeaponEventUtil.getActiveWeapon(player);
        if (weapon == null || !(weapon.getItem() instanceof Machete)) return;
        Set<Item> carried = carried(entity);
        if (carried != null) CARRIED.put(entity, new Snapshot(entity.tickCount, carried));
    }

    @SubscribeEvent(order = 1)
    public static void onLivingDrops(LivingDropsEvent event) {
        if (event.getEntity().level().isClientSide) return;
        Snapshot snapshot = CARRIED.remove(event.getEntity());
        if (snapshot == null || snapshot.tick() != event.getEntity().tickCount) return;
        for (ItemEntity drop : event.getDrops()) {
            ItemStack stack = drop.getItem();
            // 按物品种类比：装备掉落时会随机掉耐久、改 NBT，按标签比会漏掉。
            if (stack.getItem() instanceof ArmorItem || stack.getItem() instanceof TieredItem
                    || snapshot.items().contains(stack.getItem())) continue;
            stack.setCount(MeleeRules.macheteCount(stack.getCount(), RandomUtil.getInt(1, 3), stack.getMaxStackSize()));
        }
    }

    // 生物生前带着的东西（捡来的、装备、背包、驮箱）不是战利品，跟着翻倍就成了刷物品。
    // 鞍、驮箱、末影人搬的方块存的是标记不是物品，要单独补上。
    @Nullable
    static Set<Item> carried(LivingEntity entity) {
        Set<Item> items = new HashSet<>();
        try {
            collect(entity.saveWithoutId(new CompoundTag()), items);
        } catch (RuntimeException e) {
            return null;
        }
        if (entity instanceof Saddleable saddle && saddle.isSaddled()) items.add(Items.SADDLE);
        if (entity instanceof AbstractChestedHorse horse && horse.hasChest()) items.add(Items.CHEST);
        if (entity instanceof EnderMan enderman) {
            BlockState block = enderman.getCarriedBlock();
            if (block != null) items.add(block.getBlock().asItem());
        }
        items.remove(Items.AIR);
        return items;
    }

    private static void collect(Tag tag, Set<Item> items) {
        if (tag instanceof CompoundTag compound) {
            // 1.21 的物品存成 id + count（小写）；只要种类，直接按 id 查注册表
            if (compound.contains("id", Tag.TAG_STRING) && compound.contains("count", Tag.TAG_ANY_NUMERIC)) {
                ResourceLocation id = ResourceLocation.tryParse(compound.getString("id"));
                if (id != null) BuiltInRegistries.ITEM.getOptional(id).ifPresent(items::add);
            }
            for (String key : compound.getAllKeys()) collect(compound.get(key), items);
        } else if (tag instanceof ListTag list) {
            for (Tag element : list) collect(element, items);
        }
    }

    @Override
    public double getAttackDamageAmount(ItemStack itemStack) {
        // 注意：配置值必须加.get()
        return AttributesUtil.getDamage(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackDamageMachete.get()));
    }

    @Override
    public double getAttackSpeedAmount(ItemStack itemStack) {
        return AttributesUtil.getDamageSpeed(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackSpeedMachete.get(), 2));
    }

    @Override
    public double getMovementSpeedAmount(ItemStack itemStack) {
        return Math.max(0, KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.movementSpeedMachete.get(), 2));
    }

    // 1.20.1 的 canChangeDimensions()：骑乘中、被骑、睡着的不算，凋灵也不算。1.21.1 换成了 canUsePortal，
    // 那个要求活着，掉落时已经死了，所以照旧规则自己判，再问一遍新的 canChangeDimensions 给别的模组留口子
    private static boolean couldChangeDimensions(LivingEntity entity) {
        return !entity.isPassenger() && !entity.isVehicle() && !entity.isSleeping()
                && !(entity instanceof WitherBoss)
                && entity.canChangeDimensions(entity.level(), entity.level());
    }
}
