package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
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

/**
 * 灼蚀变体镰
 * Caustacyst
 */
public class Caustacyst extends ChargedKuvaWeapon {
    /** 右键重击要按住的刻数，第一人称的蓄力动作按同一个数排。 */
    public static final int WINDUP = 20;
    static final float POOL_RADIUS = 2.5F;
    static final int POOL_TICKS = 100;

    public Caustacyst(@Nonnull Item.Properties properties) {
        super(properties, WINDUP, 100);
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

    private static int tier(Player player) {
        return "poison".equalsIgnoreCase(KuvaWeaponUtil.getType(player.getMainHandItem())) ? 6 : 3;
    }

    private static void corrode(LivingEntity target, int tier, int ticks) {
        DynamicAttributeManager.apply(target, DynamicAttributes.CORROSION.createInstance(ticks, tier));
    }

    @Override
    int heavy(Player player, float power) {
        int tier = tier(player);
        int hits = 0;
        LivingEntity last = null;
        for (LivingEntity target : MeleeHit.ahead(player, null, Wave.REACH, 1.5, Wave.PIERCE)) {
            if (!connect(player, target, power * Wave.power(hits))) continue;
            hits++;
            last = target;
            if (target.isAlive()) corrode(target, tier, 100);
        }
        if (player.level() instanceof ServerLevel level) {
            Vec3 end = last != null ? last.position() : reach(level, player);
            pool(level, player, end, tier);
            KuvaFx.near(level, end, 48, FxId.CAUSTIC_WAVE, player, Math.round(POOL_RADIUS * 100), POOL_TICKS);
        }
        return hits;
    }

    // 没打到人时波走到头或撞墙为止，池子落在那里的地面上。
    private static Vec3 reach(ServerLevel level, Player player) {
        Vec3 forward = Vec3.directionFromRotation(0, player.getYRot());
        Vec3 from = player.position().add(0, .9, 0);
        BlockHitResult wall = level.clip(new ClipContext(from, from.add(forward.scale(Wave.REACH)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 stop = wall.getLocation().subtract(forward.scale(.6));
        BlockHitResult floor = level.clip(new ClipContext(stop, stop.subtract(0, 5, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return floor.getType() == HitResult.Type.MISS ? stop.subtract(0, .9, 0) : floor.getLocation();
    }

    private static void pool(ServerLevel level, Player player, Vec3 at, int tier) {
        // 借原版的滞留云占位和计时，不带药水效果；池子本身由客户端特效画，云的粒子换成空气方块碎屑就不显示了。
        AreaEffectCloud pool = new AreaEffectCloud(level, at.x, at.y, at.z) {
            @Override
            public void tick() {
                super.tick();
                if (!isRemoved() && tickCount % 10 == 1 && getOwner() instanceof Player owner) seep(owner, this, tier);
            }
        };
        pool.setOwner(player);
        pool.setRadius(POOL_RADIUS);
        pool.setDuration(POOL_TICKS);
        pool.setWaitTime(0);
        pool.setParticle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.AIR.defaultBlockState()));
        level.addFreshEntity(pool);
    }

    private static void seep(Player owner, AreaEffectCloud pool, int tier) {
        double radius = pool.getRadius();
        for (LivingEntity target : pool.level().getEntitiesOfClass(LivingEntity.class,
                pool.getBoundingBox().inflate(0, 1.5, 0),
                e -> e.isAlive() && !(e instanceof KuvaLarvlingEntity) && MeleeHit.enemy(owner, e))) {
            double dx = target.getX() - pool.getX(), dz = target.getZ() - pool.getZ();
            if (dx * dx + dz * dz > radius * radius) continue;
            corrode(target, tier, 60);
            // 失明跟着池子一起收，不然池子没了怪还要再瞎三秒
            int blind = Math.min(60, Math.max(1, pool.getDuration() - pool.tickCount));
            target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, blind, 0, false, true), owner);
            if (target instanceof Mob mob && sightless(mob)) {
                mob.setTarget(null);
                mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
            }
        }
    }

    // 失明对怪物本身没有作用，靠清掉仇恨让它看不见人；玄骸和凋灵、末影龙这类首领不吃这一下。
    private static boolean sightless(Mob mob) {
        return !(mob instanceof KuvaMasterEntity) && mob.canUsePortal(false);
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
    public AttributeModifier.Operation getMovementSpeedOperation() {
        return AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
    }
}