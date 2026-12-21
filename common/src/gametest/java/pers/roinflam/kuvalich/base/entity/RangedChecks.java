package pers.roinflam.kuvalich.base.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import pers.roinflam.kuvalich.init.KuvaLichEntities;
import pers.roinflam.kuvalich.mercy.MercyState;
import pers.roinflam.kuvalich.nemesis.KuvaAppearance;
import pers.roinflam.kuvalich.nemesis.KuvaArmory;

import java.util.UUID;

public final class RangedChecks {
    private RangedChecks() {}

    public static void run(GameTestHelper h) {
        var world = h.getLevel();
        var soldier = KuvaLichEntities.KUVA_SLAVE.get().create(world);
        var larva = KuvaLichEntities.KUVA_LARVLING.get().create(world);
        var lich = KuvaLichEntities.KUVA_MASTER.get().create(world);
        boolean enabled = KuvaArmory.gunsEnabled();
        h.assertTrue(KuvaArmory.poolSize() == (enabled ? 33 : 14), "可用武器数不符");
        h.assertTrue(KuvaRangedGoal.style(larva) == null, "幼体不应参与远程攻击");
        lich.setDemoWeapon(0);
        h.assertTrue(KuvaRangedGoal.style(lich) == null, "近战玄骸不能远射");
        for (int i = 0; i < 24; i++) {
            soldier.setUUID(new UUID(0, i));
            boolean armed = KuvaAppearance.of(soldier) == KuvaAppearance.TROOPER;
            h.assertTrue((KuvaRangedGoal.style(soldier) != null) == (armed && enabled), "外观、枪包和奴仆技能不符");
        }
        var seen = new java.util.HashSet<Integer>();
        for (int seed = 0; seed < 2048; seed++) seen.add(KuvaArmory.pick(seed));
        h.assertTrue(seen.size() == KuvaArmory.poolSize() && seen.contains(KuvaArmory.GHOULSAW)
                && (enabled || seen.stream().noneMatch(KuvaArmory::ranged)), "奖励池缺项或包含禁用武器");
        var saw = KuvaArmory.reward(KuvaArmory.GHOULSAW, "radiation", 19);
        h.assertTrue(KuvaArmory.index(saw) == KuvaArmory.GHOULSAW && !saw.isEmpty()
                && KuvaArmory.id(KuvaArmory.GHOULSAW).equals("kuva_ghoulsaw"), "电锯档案读写错误");
        for (int i = KuvaArmory.ZARR; i < KuvaArmory.GHOULSAW; i++) {
            lich.setDemoWeapon(i);
            if (!enabled) {
                h.assertTrue(KuvaRangedGoal.style(lich) == null && !KuvaArmory.stack(i).isEmpty()
                        && !KuvaArmory.ranged(KuvaArmory.index(KuvaArmory.stack(i))), "禁用时旧武器应回退");
            } else {
                var style = KuvaRangedGoal.style(lich);
                h.assertTrue(style != null && (i == KuvaArmory.NUKOR) == (style == KuvaRangedGoal.Style.NUKOR)
                        && (i != KuvaArmory.ZARR || style == KuvaRangedGoal.Style.ZARR), "玄骸武器与技能不符");
                if (i == KuvaArmory.ZARR || i == KuvaArmory.NUKOR) exercise(h, lich);
            }
        }
        if (!enabled) return;
        for (int i = 0; i < 24; i++) {
            soldier.setUUID(new UUID(0, i));
            if (KuvaRangedGoal.style(soldier) == KuvaRangedGoal.Style.TROOPER) {
                exercise(h, soldier);
                return;
            }
        }
        h.assertTrue(false, "缺少持枪奴仆");
    }

    private static void exercise(GameTestHelper h, AbstractKuva mob) {
        var world = h.getLevel();
        Vec3 pos = h.absoluteVec(new Vec3(1.5, 1, 1.5));
        mob.moveTo(pos);
        var dummy = EntityType.HUSK.create(world);
        dummy.moveTo(pos.add(2, 0, 0));
        world.addFreshEntity(dummy);
        mob.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(10);
        mob.setTarget(dummy);
        var goal = new KuvaRangedGoal(mob);
        BlockPos cover = mob.blockPosition().offset(3, 0, 0);
        try {
            h.assertTrue(!goal.canUse(), "近身应切回近战");
            dummy.moveTo(pos.add(7, 0, 0));
            mob.getSensing().tick();
            h.assertTrue(mob.getSensing().hasLineOfSight(dummy), "场地遮挡了测试目标");
            h.assertTrue(goal.canUse(), "开阔地应开始瞄准 " + mob.getType());
            mob.setMercyState(MercyState.DOWNED);
            h.assertTrue(!goal.canContinueToUse(), "跪地后不应继续瞄准");
            mob.setMercyState(MercyState.NONE);
            mob.setTarget(dummy);
            for (int dy = 0; dy < 4; dy++) world.setBlockAndUpdate(cover.above(dy), Blocks.STONE.defaultBlockState());
            mob.getSensing().tick();
            h.assertTrue(!goal.canUse(), "不可隔墙瞄准");
            for (int dy = 0; dy < 4; dy++) world.setBlockAndUpdate(cover.above(dy), Blocks.AIR.defaultBlockState());
            mob.getSensing().tick();
            h.assertTrue(goal.canUse(), "移除遮挡后不再瞄准");
            mob.setYRot(90F);
            mob.setYBodyRot(90F);
            goal.start();
            float hp = dummy.getHealth();
            for (int i = 0; i < 5; ++i) {
                float before = mob.getYRot();
                goal.tick();
                h.assertTrue(Math.abs(Mth.wrapDegrees(mob.getYRot() - before)) <= 30.01F, "背身转向过快");
            }
            int ticks = KuvaRangedGoal.style(mob).anticipation;
            for (int i = 0; i < ticks; i++) goal.tick();
            h.assertTrue(Math.abs(Mth.wrapDegrees(mob.yBodyRot + 90F)) < 1F, "开火前应转向目标");
            h.assertTrue(hp == dummy.getHealth(), "抬手期间不能提前结算");
            goal.tick();
            if (KuvaRangedGoal.style(mob) == KuvaRangedGoal.Style.ZARR) {
                h.assertTrue(hp == dummy.getHealth(), "炮击飞行时不应提前结算");
                for (int i = 0; i < KuvaRangedGoal.FLIGHT_TICKS; i++) goal.tick();
            }
            h.assertTrue(hp > dummy.getHealth(), "瞄准结束未命中");
            float after = dummy.getHealth();
            dummy.invulnerableTime = 0;
            for (int i = 0; i <= ticks; i++) goal.tick();
            h.assertTrue(after == dummy.getHealth(), "冷却中重复结算");
        } finally {
            goal.stop();
            for (int dy = 0; dy < 4; dy++) world.setBlockAndUpdate(cover.above(dy), Blocks.AIR.defaultBlockState());
            mob.setTarget(null);
            dummy.discard();
        }
    }
}
