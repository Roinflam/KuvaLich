package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.world.WorldServer;
import net.minecraft.potion.PotionEffect;
import net.minecraft.init.MobEffects;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.AxisAlignedBB;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.ServerStoppedEvent;
import pers.roinflam.kuvalich.bus.event.ServerTickEvent;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.dynamicattribute.DynamicAttributeManager;
import pers.roinflam.kuvalich.dynamicattribute.DynamicAttributes;
import pers.roinflam.kuvalich.entity.KuvaLarvlingEntity;
import pers.roinflam.kuvalich.entity.KuvaMasterEntity;
import pers.roinflam.kuvalich.fx.FxId;
import pers.roinflam.kuvalich.fx.KuvaFx;
import pers.roinflam.kuvalich.utils.AttributesUtil;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;
import pers.roinflam.kuvalich.utils.RandomUtil;

import javax.annotation.Nonnull;
import pers.roinflam.kuvalich.mc112.attr.Operation;

/**
 * 灼蚀变体镰
 * Caustacyst
 */
@EventBusSubscriber
public class Caustacyst extends ChargedKuvaWeapon {
    /** 右键重击要按住的刻数，第一人称的蓄力动作按同一个数排。 */
    public static final int WINDUP = 20;
    static final float POOL_RADIUS = 2.5F;
    static final int POOL_TICKS = 100;

    public Caustacyst() {
        super(WINDUP, 100);
    }

    @Override
    public ItemStack getBaseAttribute(ItemStack itemStack) {
        double damage = RandomUtil.percentageChance(95) ? 1.0 : RandomUtil.getInt(80, 120) / 100.0;
        return setBaseWeaponAttribute(itemStack, damage, 0.09, 2.0, 0.37);
    }

    static boolean strike(MeleeHit hit) {
        corrode(hit.target(), tier(hit.player()), 100);
        return true;
    }

    /** 腐蚀波的射程、最多穿过几个敌人和伤害倍率。单拎出来是为了不起游戏也能测。 */
    static final class Wave {
        static final double REACH = 12;
        static final int PIERCE = 8;

        /** 对第几个敌人的伤害倍率，每穿过一个掉两成。 */
        static float power(int struck) {
            return 1.8F * (float) Math.pow(.8, Math.max(0, struck));
        }
    }

    private static int tier(EntityPlayer player) {
        return "poison".equalsIgnoreCase(KuvaWeaponUtil.getType(player.getHeldItemMainhand())) ? 6 : 3;
    }

    private static void corrode(EntityLivingBase target, int tier, int ticks) {
        DynamicAttributeManager.apply(target, DynamicAttributes.CORROSION.createInstance(ticks, tier));
    }

    @Override
    int heavy(EntityPlayer player, float power) {
        int tier = tier(player);
        int hits = 0;
        EntityLivingBase last = null;
        for (EntityLivingBase target : MeleeHit.ahead(player, null, Wave.REACH, 1.5, Wave.PIERCE)) {
            if (!connect(player, target, power * Wave.power(hits))) continue;
            hits++;
            last = target;
            if (target.isEntityAlive()) corrode(target, tier, 100);
        }
        if (player.world instanceof WorldServer level) {
            Vec3d end = last != null ? last.getPositionVector() : reach(level, player);
            POOLS.add(new Pool(level, player.getUniqueID(), end, tier));
            KuvaFx.near(level, end, 48, FxId.CAUSTIC_WAVE, player, Math.round(POOL_RADIUS * 100), POOL_TICKS);
        }
        return hits;
    }

    // 没打到人时波走到头或撞墙为止，池子落在那里的地面上。
    private static Vec3d reach(WorldServer level, EntityPlayer player) {
        Vec3d forward = Vec3d.fromPitchYaw(0, player.rotationYaw);
        Vec3d from = player.getPositionVector().addVector(0, .9, 0);
        Vec3d to = from.add(forward.scale(Wave.REACH));
        RayTraceResult wall = level.rayTraceBlocks(from, to, false, true, false);
        Vec3d stop = (wall != null && wall.typeOfHit == RayTraceResult.Type.BLOCK ? wall.hitVec : to)
                .subtract(forward.scale(.6));
        RayTraceResult floor = level.rayTraceBlocks(stop, stop.subtract(0, 5, 0), false, true, false);
        return floor == null || floor.typeOfHit != RayTraceResult.Type.BLOCK ? stop.subtract(0, .9, 0) : floor.hitVec;
    }

    // 1.20.1 借原版滞留云占位计时；1.12.2 的云在客户端总会冒粒子，这里改成服务端自己记时，池子照样只由客户端特效画。
    private static final List<Pool> POOLS = new ArrayList<>();

    private static final class Pool {
        final WorldServer level;
        final UUID owner;
        final Vec3d at;
        final int tier;
        int age;

        Pool(WorldServer level, UUID owner, Vec3d at, int tier) {
            this.level = level;
            this.owner = owner;
            this.at = at;
            this.tier = tier;
        }
    }

    @SubscribeEvent
    public static void tickPools(ServerTickEvent.Post event) {
        if (POOLS.isEmpty()) return;
        Iterator<Pool> it = POOLS.iterator();
        while (it.hasNext()) {
            Pool pool = it.next();
            pool.age++;
            if (pool.age >= POOL_TICKS || pool.level.getMinecraftServer() != event.getServer()) {
                it.remove();
                continue;
            }
            EntityPlayer owner = pool.level.getPlayerEntityByUUID(pool.owner);
            if (pool.age % 10 == 1 && owner != null) seep(owner, pool);
        }
    }

    @SubscribeEvent
    public static void clearPools(ServerStoppedEvent event) {
        POOLS.clear();
    }

    private static void seep(EntityPlayer owner, Pool pool) {
        double radius = POOL_RADIUS;
        AxisAlignedBB area = new AxisAlignedBB(pool.at.x - radius, pool.at.y, pool.at.z - radius,
                pool.at.x + radius, pool.at.y + .5, pool.at.z + radius).grow(0, 1.5, 0);
        for (EntityLivingBase target : pool.level.getEntitiesWithinAABB(EntityLivingBase.class, area,
                e -> e.isEntityAlive() && !(e instanceof KuvaLarvlingEntity) && MeleeHit.enemy(owner, e))) {
            double dx = target.posX - pool.at.x, dz = target.posZ - pool.at.z;
            if (dx * dx + dz * dz > radius * radius) continue;
            corrode(target, pool.tier, 60);
            // 失明跟着池子一起收，不然池子没了怪还要再瞎三秒
            int blind = Math.min(60, Math.max(1, POOL_TICKS - pool.age));
            target.addPotionEffect(new PotionEffect(MobEffects.BLINDNESS, blind, 0, false, true));
            if (target instanceof EntityLiving mob && sightless(mob)) {
                mob.setAttackTarget(null);
            }
        }
    }

    // 失明对怪物本身没有作用，靠清掉仇恨让它看不见人；玄骸和凋灵、末影龙这类首领不吃这一下。
    private static boolean sightless(EntityLiving mob) {
        return !(mob instanceof KuvaMasterEntity) && mob.isNonBoss();
    }

    @Override
    public double getAttackDamageAmount(ItemStack itemStack) {
        return AttributesUtil.getDamage(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackDamageCaustacyst.get()));
    }

    @Override
    public double getAttackSpeedAmount(ItemStack itemStack) {
        return AttributesUtil.getDamageSpeed(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackSpeedCaustacyst.get()));
    }

    @Override
    public double getMovementSpeedAmount(ItemStack itemStack) {
        return Math.max(0, KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.movementSpeedCaustacyst.get()));
    }

    @Override
    public Operation getMovementSpeedOperation() {
        return Operation.MULTIPLY_BASE;
    }
}