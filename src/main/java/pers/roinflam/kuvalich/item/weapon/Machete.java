package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTBase;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.AbstractChestHorse;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemHoe;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;
import net.minecraft.init.Items;
import net.minecraft.init.Blocks;
import net.minecraftforge.common.util.Constants;
import net.minecraft.block.state.IBlockState;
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

import javax.annotation.Nullable;

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import javax.annotation.Nonnull;
import com.github.bsideup.jabel.Desugar;
import net.minecraftforge.common.util.Constants;

/**
 * 砍刀
 * Machete
 */
@EventBusSubscriber
public class Machete extends AbstractKuvaWeapon {
    private static final Map<EntityLivingBase, Snapshot> CARRIED = Collections.synchronizedMap(new WeakHashMap<>());

    // 死亡和掉落在同一刻；被取消的死亡（图腾、倒地保护）留下的快照到下次掉落时已过期，不能拿来翻倍。
    private @Desugar record Snapshot(int tick, Set<Item> items) {
    }

    public Machete() {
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
        EntityLivingBase entity = event.getEntity();
        if (entity.world.isRemote) return;
        CARRIED.remove(entity);
        if (!(event.getSource().getTrueSource() instanceof EntityPlayer player)) return;
        if (!(entity instanceof EntityAnimal || entity instanceof EntityMob) || !entity.isNonBoss()) return;
        ItemStack weapon = WeaponEventUtil.getActiveWeapon(player);
        if (weapon == null || !(weapon.getItem() instanceof Machete)) return;
        Set<Item> carried = carried(entity);
        if (carried != null) CARRIED.put(entity, new Snapshot(entity.ticksExisted, carried));
    }

    @SubscribeEvent(order = 1)
    public static void onLivingDrops(LivingDropsEvent event) {
        if (event.getEntity().world.isRemote) return;
        Snapshot snapshot = CARRIED.remove(event.getEntity());
        if (snapshot == null || snapshot.tick() != event.getEntity().ticksExisted) return;
        for (EntityItem drop : event.getDrops()) {
            ItemStack stack = drop.getItem();
            // 按物品种类比：装备掉落时会随机掉耐久、改 NBT，按标签比会漏掉。
            if (stack.getItem() instanceof ItemArmor || stack.getItem() instanceof ItemTool
                    || stack.getItem() instanceof ItemSword || stack.getItem() instanceof ItemHoe
                    || snapshot.items().contains(stack.getItem())) continue;
            stack.setCount(MeleeRules.macheteCount(stack.getCount(), RandomUtil.getInt(1, 3), stack.getMaxStackSize()));
        }
    }

    // 生物生前带着的东西（捡来的、装备、背包、驮箱）不是战利品，跟着翻倍就成了刷物品。
    // 鞍、驮箱、末影人搬的方块存的是标记不是物品，要单独补上。
    @Nullable
    static Set<Item> carried(EntityLivingBase entity) {
        Set<Item> items = new HashSet<>();
        try {
            collect(entity.writeToNBT(new NBTTagCompound()), items);
        } catch (RuntimeException e) {
            return null;
        }
        // 马的鞍存在 SaddleItem 里，上面已经收到；猪的鞍只是个标记
        if (entity instanceof EntityPig pig && pig.getSaddled()) items.add(Items.SADDLE);
        if (entity instanceof AbstractChestHorse horse && horse.hasChest()) items.add(Item.getItemFromBlock(Blocks.CHEST));
        if (entity instanceof EntityEnderman enderman) {
            IBlockState block = enderman.getHeldBlockState();
            if (block != null) items.add(Item.getItemFromBlock(block.getBlock()));
        }
        items.remove(Items.AIR);
        return items;
    }

    private static void collect(NBTBase tag, Set<Item> items) {
        if (tag instanceof NBTTagCompound compound) {
            if (compound.hasKey("id", Constants.NBT.TAG_STRING) && compound.hasKey("Count", Constants.NBT.TAG_ANY_NUMERIC)) {
                ItemStack stack = new ItemStack(compound);
                if (!stack.isEmpty()) items.add(stack.getItem());
            }
            for (String key : compound.getKeySet()) collect(compound.getTag(key), items);
        } else if (tag instanceof NBTTagList list) {
            for (NBTBase element : list) collect(element, items);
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
}