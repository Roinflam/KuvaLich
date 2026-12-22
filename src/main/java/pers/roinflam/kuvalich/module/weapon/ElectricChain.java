package pers.roinflam.kuvalich.module.weapon;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.item.weapon.WeaponTrait;
import pers.roinflam.kuvalich.mc112.damage.MobType;
import pers.roinflam.kuvalich.mc112.entity.Entities;
import pers.roinflam.kuvalich.mc112.math.Vec3s;
import pers.roinflam.kuvalich.module.weapon.element.ChainPath;
import pers.roinflam.kuvalich.module.weapon.element.ElementParticleEffects;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** 电击触发后，从主目标直接连到周围每个敌人的那一下。旁边的只受伤害，不麻痹。 */
public final class ElectricChain {

    /** 同一名攻击者对同一只：半秒内触发多少次都只连锁一次，也只被连到一次。霰弹、速射一秒几十次触发靠它收住 */
    public static final int INTERVAL_TICKS = 10;
    private static final int MAX_CANDIDATES = 16;

    private static final ChainPath.Cooldown STARTED = new ChainPath.Cooldown(INTERVAL_TICKS);
    private static final ChainPath.Cooldown LINKED = new ChainPath.Cooldown(INTERVAL_TICKS);

    private ElectricChain() {
    }

    /** 目标自身对电击的增减：亡灵更疼，有护盾减半 */
    static double typeMultiplier(EntityLivingBase target) {
        double k = MobType.of(target).equals(MobType.UNDEAD) ? 1.5 : 1.0;
        return target.getAbsorptionAmount() > 0 ? k * 0.5 : k;
    }

    /**
     * @param baseDamage 没乘目标增减的电击伤害
     * @param mainDamage 主目标那一下，连带的不会比它高
     */
    public static void spread(EntityPlayer attacker, EntityLivingBase main, float baseDamage, float mainDamage) {
        var config = ModConfig.KUVA_LICH;
        int limit = config.electricChainTargets.get();
        double radius = config.electricChainRadius.get();
        if (limit <= 0 || radius <= 0 || !(main.world instanceof WorldServer level) || attacker.world != level
                || WeaponCombatHandler.isApplyingSplash()) {
            return;
        }
        long now = level.getMinecraftServer().getTickCounter();
        int owner = attacker.getEntityId();
        if (!STARTED.ready(owner, main.getEntityId(), now)) return;
        STARTED.mark(owner, main.getEntityId(), now);
        LINKED.mark(owner, main.getEntityId(), now);

        List<EntityLivingBase> near = new ArrayList<>(level.getEntitiesWithinAABB(EntityLivingBase.class,
                main.getEntityBoundingBox().grow(radius),
                e -> e != main && canChainTo(attacker, e) && LINKED.ready(owner, e.getEntityId(), now)));
        if (near.isEmpty()) return;
        near.sort(Comparator.comparingDouble(e -> e.getDistanceSq(main)));
        int count = Math.min(MAX_CANDIDATES, near.size()) + 1;
        Vec3d[] at = new Vec3d[count];
        double[][] points = new double[count][];
        for (int i = 0; i < count; i++) {
            at[i] = Vec3s.center((i == 0 ? main : near.get(i - 1)).getEntityBoundingBox());
            points[i] = new double[]{at[i].x, at[i].y, at[i].z};
        }
        List<Integer> links = ChainPath.pick(points, radius, limit, to ->
                level.rayTraceBlocks(at[0], at[to], false, true, false) == null);

        double ratio = config.electricChainDamage.get();
        for (int to : links) {
            EntityLivingBase target = near.get(to - 1);
            // 前一个可能引爆或带走后面的目标，轮到它时重新认一遍
            if (!canChainTo(attacker, target)) continue;
            float damage = (float) Math.min(mainDamage, baseDamage * ratio * typeMultiplier(target));
            if (!WeaponCombatHandler.electricChainHit(attacker, main, target, damage)) continue;
            LINKED.mark(owner, target.getEntityId(), now);
            ElementParticleEffects.chain(target, main);
        }
    }

    /** 没被惹到的末影人、僵尸猪灵不连，免得电一只惹一群 */
    static boolean canChainTo(EntityPlayer attacker, EntityLivingBase other) {
        return !Entities.isRemoved(other) && other.getHealth() > 0 && WeaponTrait.canSpreadTo(attacker, other)
                && (!(other instanceof EntityEnderman || other instanceof EntityPigZombie)
                || other.getRevengeTarget() == attacker || ((EntityLiving) other).getAttackTarget() == attacker);
    }
}
