package pers.roinflam.kuvalich.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.init.KuvaLichEntities;
import pers.roinflam.kuvalich.item.weapon.MeleeSlam;
import pers.roinflam.kuvalich.item.weapon.WeaponTrait;
import pers.roinflam.kuvalich.mercy.MercyState;
import pers.roinflam.kuvalich.module.weapon.WeaponCombatHandler;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.Locale;

@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MeleeSlamTests {
    private static final String BATCH = "kl_melee_slam";
    private static final String LIMIT = "kl_cfg_slam_limit";

    private static ItemStack weapon(WeaponTrait trait) {
        return new ItemStack(BuiltInRegistries.ITEM.get(KuvaIds.of(Reference.MOD_ID, trait.name().toLowerCase(Locale.ROOT))));
    }

    private static Vec3 arena(GameTestHelper h) {
        BlockPos c = KuvaTestKit.center(h);
        KuvaTestKit.openArena(h, c.getX() - 4, c.getX() + 4, c.getZ() - 4, c.getZ() + 4, 0);
        return Vec3.atBottomCenterOf(h.absolutePos(c.above()));
    }

    private static ServerPlayer actor(GameTestHelper h, Vec3 floor, WeaponTrait trait) {
        ServerPlayer p = KuvaTestKit.player(h);
        p.setItemInHand(InteractionHand.MAIN_HAND, weapon(trait));
        p.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(20);
        p.setPos(floor.add(0, 2, 0));
        p.setOnGround(false);
        p.setXRot(90);
        return p;
    }

    private static Zombie dummy(GameTestHelper h, Vec3 at) {
        Zombie z = EntityType.ZOMBIE.create(h.getLevel());
        z.setNoAi(true);
        z.setPos(at);
        z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        z.setHealth(1000);
        h.getLevel().addFreshEntity(z);
        return z;
    }

    private static void land(ServerPlayer p, Vec3 at) {
        p.setPos(at);
        p.setOnGround(true);
        MeleeSlam.tick(p);
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void meleeOnlyAndRisingJump(GameTestHelper h) {
        Vec3 floor = arena(h);
        ServerPlayer p = actor(h, floor, WeaponTrait.PENNANT);
        p.setXRot(24.99F);
        h.assertTrue(!MeleeSlam.canStart(p), "视角过平仍能下击");
        p.setXRot(25);
        p.startUsingItem(InteractionHand.MAIN_HAND);
        h.assertTrue(!MeleeSlam.start(p), "右键蓄力时不能下击");
        p.stopUsingItem();
        p.getAbilities().flying = true;
        h.assertTrue(!MeleeSlam.start(p), "飞行中不能下击");
        p.getAbilities().flying = false;
        p.setNoGravity(true);
        h.assertTrue(!MeleeSlam.start(p), "无重力状态不能下击");
        p.setNoGravity(false);
        p.setItemInHand(InteractionHand.OFF_HAND, weapon(WeaponTrait.KUVA_SHILDEG));
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        h.assertTrue(!MeleeSlam.start(p), "不应靠副手武器或普通剑触发");
        p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        for (WeaponTrait trait : WeaponTrait.values()) {
            p.setItemInHand(InteractionHand.MAIN_HAND, weapon(trait));
            p.setDeltaMovement(0, .32, 0);
            h.assertTrue(MeleeSlam.canStart(p) && MeleeSlam.start(p), "离地上升应能触发 " + trait);
            h.assertTrue(MeleeSlam.active(p) && MeleeSlam.protects(p) && !MeleeSlam.start(p), "俯冲状态或重复触发错误");
            Vec3 v = p.getDeltaMovement();
            Vec3 flat = new Vec3(p.getLookAngle().x, 0, p.getLookAngle().z).normalize();
            Vec3 vFlat = new Vec3(v.x, 0, v.z);
            // 对着准星落点斜冲，水平分量顺着视线
            h.assertTrue(v.y < 0 && (vFlat.lengthSqr() < 1e-4 || vFlat.normalize().dot(flat) > .9),
                    "速度应朝准星落点斜向下");
            MeleeSlam.clear(p);
            h.assertTrue(!MeleeSlam.active(p) && !MeleeSlam.protects(p), "清理后仍免摔伤");
        }
        p.setPos(floor);
        h.assertTrue(!MeleeSlam.start(p), "脚仍在地上，不能只凭离地标志触发");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void abortOnSwapTimeoutAndDiscontinuity(GameTestHelper h) {
        Vec3 floor = arena(h);
        ServerPlayer p = actor(h, floor, WeaponTrait.REAPER_PRIME);
        Zombie z = dummy(h, floor.add(1, 0, 0));
        p.fallDistance = 6;
        h.assertTrue(MeleeSlam.start(p), "替换测试未启动");
        p.setItemInHand(InteractionHand.MAIN_HAND, p.getMainHandItem().copy());
        h.assertTrue(!MeleeSlam.protects(p), "同类不同物品不能继承保护");
        MeleeSlam.tick(p);
        h.assertTrue(!MeleeSlam.active(p) && p.fallDistance == 6, "中断不能抹去已有落差");
        MeleeSlam.clear(p);
        int oldSlot = p.getInventory().selected;
        int other = (oldSlot + 1) % 9;
        h.assertTrue(MeleeSlam.start(p), "换槽测试未启动");
        p.getInventory().selected = other;
        MeleeSlam.tick(p);
        p.getInventory().selected = oldSlot;
        h.assertTrue(!MeleeSlam.active(p), "换槽未中断");
        MeleeSlam.clear(p);
        h.assertTrue(MeleeSlam.start(p), "超时测试未启动");
        p.tickCount += 60;
        h.assertTrue(!MeleeSlam.protects(p), "超时后仍免摔伤");
        MeleeSlam.tick(p);
        MeleeSlam.clear(p);
        h.assertTrue(MeleeSlam.start(p), "位移测试未启动");
        land(p, floor.add(3, 0, 0));
        h.assertTrue(!MeleeSlam.active(p) && !MeleeSlam.protects(p) && z.getHealth() == 1000, "异常位移不应触发范围伤害");
        MeleeSlam.clear(p);
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void partialBlockLandingAndRecovery(GameTestHelper h) {
        Vec3 floor = arena(h);
        BlockPos c = KuvaTestKit.center(h);
        h.setBlock(c.above(), Blocks.STONE_SLAB);
        ServerPlayer p = actor(h, floor, WeaponTrait.PRISMA_VERITUX);
        Zombie near = dummy(h, floor.add(1.65, 0, 0));
        Zombie far = dummy(h, floor.add(-3.8, 0, 0));
        h.assertTrue(MeleeSlam.start(p), "棱晶真理巨剑下击未启动");
        p.setPos(floor.add(0, 1.12, 0));
        MeleeSlam.tick(p);
        h.assertTrue(MeleeSlam.active(p) && near.getHealth() == 1000, "离地时不应提前打击");
        p.setPos(floor.add(0, .5, 0));
        p.setOnGround(true);
        h.assertTrue(MeleeSlam.protects(p), "半砖支撑时应暂时免摔伤");
        MeleeSlam.tick(p);
        float hit = near.getHealth();
        h.assertTrue(hit < 1000 && far.getHealth() < 1000 && hit < far.getHealth(), "重型范围或距离衰减错误");
        h.assertTrue(!MeleeSlam.active(p) && !MeleeSlam.protects(p), "触地后未解除保护");
        near.invulnerableTime = 0;
        MeleeSlam.tick(p);
        h.assertTrue(near.getHealth() == hit, "同一落点被重复结算");
        h.assertTrue(h.getLevel().getBlockState(h.absolutePos(c.above())).is(Blocks.STONE_SLAB), "不得破坏落地点");
        p.setItemInHand(InteractionHand.MAIN_HAND, weapon(WeaponTrait.MACHETE));
        p.setPos(floor.add(0, 2, 0));
        p.setOnGround(false);
        p.tickCount += 9;
        h.assertTrue(!MeleeSlam.start(p), "换武器绕过了恢复期");
        p.tickCount++;
        h.assertTrue(MeleeSlam.start(p), "恢复后应允许再次起手");
        float farHit = far.getHealth();
        far.invulnerableTime = 0;
        land(p, floor.add(0, .5, 0));
        h.assertTrue(far.getHealth() == farHit, "轻武器不应覆盖重武器外圈");
        MeleeSlam.clear(p);
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void supportSightAndProtectedTargets(GameTestHelper h) {
        Vec3 floor = arena(h);
        ServerPlayer p = actor(h, floor, WeaponTrait.KUVA_SHILDEG);
        Zombie visible = dummy(h, floor.add(1.5, 0, 0));
        h.assertTrue(MeleeSlam.start(p), "支撑测试未启动");
        land(p, floor.add(0, .85, 0));
        h.assertTrue(visible.getHealth() == 1000 && !MeleeSlam.protects(p), "脚下悬空时伪造落地不应生效");
        MeleeSlam.clear(p);
        p.setPos(floor.add(0, 2, 0));
        p.setOnGround(false);
        Zombie blocked = dummy(h, floor.add(0, 0, 2.7));
        BlockPos wall = BlockPos.containing(floor.add(0, 0, 1));
        h.getLevel().setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        h.getLevel().setBlockAndUpdate(wall.above(), Blocks.STONE.defaultBlockState());
        Zombie ally = dummy(h, floor.add(-1.6, 0, 0));
        Wolf pet = EntityType.WOLF.create(h.getLevel());
        pet.tame(p);
        pet.setPos(floor.add(1, 0, -1));
        h.getLevel().addFreshEntity(pet);
        var larva = KuvaLichEntities.KUVA_LARVLING.get().create(h.getLevel());
        var master = KuvaLichEntities.KUVA_MASTER.get().create(h.getLevel());
        larva.setPos(floor.add(-1, 0, -1));
        master.setPos(floor.add(0, 0, -2.4));
        master.setMercyState(MercyState.DOWNED);
        h.getLevel().addFreshEntity(larva);
        h.getLevel().addFreshEntity(master);
        float petHealth = pet.getHealth(), larvaHealth = larva.getHealth(), masterHealth = master.getHealth();
        Scoreboard board = h.getLevel().getScoreboard();
        PlayerTeam team = board.addPlayerTeam("kl_slam_" + p.getId());
        try {
            board.addPlayerToTeam(p.getScoreboardName(), team);
            board.addPlayerToTeam(ally.getScoreboardName(), team);
            h.assertTrue(MeleeSlam.start(p), "目标排除测试未启动");
            land(p, floor);
            h.assertTrue(visible.getHealth() < 1000 && blocked.getHealth() == 1000, "可见目标或隔墙排除错误");
            h.assertTrue(ally.getHealth() == 1000 && pet.getHealth() == petHealth, "误伤队友或宠物");
            h.assertTrue(larva.getHealth() == larvaHealth && master.getHealth() == masterHealth, "误伤幼体或倒地玄骸");
        } finally {
            board.removePlayerTeam(team);
            MeleeSlam.clear(p);
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = LIMIT)
    public static void uncappedPowerAndSharedBudget(GameTestHelper h) {
        Vec3 floor = arena(h);
        ServerPlayer p = actor(h, floor, WeaponTrait.ARCA_TITRON);
        KuvaTestKit.override(ModConfig.KUVA_LICH.splashMaxTargets, 1);
        p.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(400);
        Zombie first = dummy(h, floor.add(1, 0, 0));
        Zombie second = dummy(h, floor.add(-2.5, 0, 0));
        h.assertTrue(MeleeSlam.start(p), "高攻击力下击未启动");
        land(p, floor);
        h.assertTrue(first.isAlive() && first.getHealth() < 600 && second.getHealth() == 1000,
                "伤害没有随攻击力增长，或没有按距离共用附伤名额");
        h.assertTrue(!WeaponCombatHandler.secondaryHit(p, second, 5), "附伤限额未生效");
        h.assertTrue(!WeaponCombatHandler.isApplyingSplash() && WeaponCombatHandler.splashMainTarget() == null, "附伤状态残留");
        MeleeSlam.clear(p);
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void diveFollowsCrosshairWithinReach(GameTestHelper h) {
        Vec3 floor = arena(h);
        ServerPlayer p = actor(h, floor.add(-3.5, 0, 0), WeaponTrait.GRAM_PRIME);
        p.setPos(floor.add(-3.5, 1.5, 0));
        p.setYRot(-90);
        p.setXRot(40);
        h.assertTrue(MeleeSlam.start(p), "斜向下击未启动");
        Vec3 v = p.getDeltaMovement();
        h.assertTrue(v.x > 1 && v.y < 0 && Math.abs(v.z) < .05, "应顺着准星斜向冲下 " + v);
        h.assertTrue(Math.abs(v.length() - MeleeSlam.SPEED) < .01, "俯冲速度异常 " + v.length());
        MeleeSlam.clear(p);

        p.setPos(floor.add(-3.5, 1.2, 0));
        h.assertTrue(!MeleeSlam.canStart(p), "原地小跳的落差不应发动下击");

        p.setPos(floor.add(-3.5, 1.5, 0));
        p.setXRot(25);
        BlockPos wall = BlockPos.containing(floor.add(-1, 0, 0));
        h.getLevel().setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        h.getLevel().setBlockAndUpdate(wall.above(), Blocks.STONE.defaultBlockState());
        h.getLevel().setBlockAndUpdate(wall.above(2), Blocks.STONE.defaultBlockState());
        MeleeSlam.Plan plan = MeleeSlam.plan(p);
        h.assertTrue(plan.target().x < wall.getX() && !plan.ground(), "落点应停在墙前 " + plan.target());
        p.setXRot(26);
        Vec3 far = MeleeSlam.plan(p).target();
        h.assertTrue(far.distanceTo(p.position()) <= MeleeSlam.MAX_REACH + 1e-6, "超出最大位移");
        h.succeed();
    }

    @AfterBatch(batch = BATCH)
    public static void afterBatch(ServerLevel level) {
        KuvaTestKit.afterBatch(level);
    }

    @AfterBatch(batch = LIMIT)
    public static void afterLimit(ServerLevel level) {
        KuvaTestKit.afterBatch(level);
    }
}
