package pers.roinflam.kuvalich.gametest;

import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.entity.KuvaLarvlingEntity;
import pers.roinflam.kuvalich.entity.KuvaMasterEntity;
import pers.roinflam.kuvalich.init.KuvaLichEntities;
import pers.roinflam.kuvalich.item.weapon.MeleeSlam;
import pers.roinflam.kuvalich.item.weapon.WeaponTrait;
import pers.roinflam.kuvalich.mc112test.AfterBatch;
import pers.roinflam.kuvalich.mc112test.GameTest;
import pers.roinflam.kuvalich.mc112test.GameTestHelper;
import pers.roinflam.kuvalich.mc112test.GameTestHolder;
import pers.roinflam.kuvalich.mc112test.PrefixGameTestTemplate;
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
        return new ItemStack(ForgeRegistries.ITEMS.getValue(KuvaIds.of(Reference.MOD_ID, trait.name().toLowerCase(Locale.ROOT))));
    }

    private static Vec3d arena(GameTestHelper h) {
        BlockPos c = KuvaTestKit.center(h);
        KuvaTestKit.openArena(h, c.getX() - 4, c.getX() + 4, c.getZ() - 4, c.getZ() + 4, 0);
        BlockPos above = h.absolutePos(c.up());
        return new Vec3d(above.getX() + 0.5D, above.getY(), above.getZ() + 0.5D);
    }

    private static EntityPlayerMP actor(GameTestHelper h, Vec3d floor, WeaponTrait trait) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        p.setHeldItem(EnumHand.MAIN_HAND, weapon(trait));
        p.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(20);
        p.setPosition(floor.x, floor.y + 2, floor.z);
        p.onGround = false;
        p.rotationPitch = 90;
        return p;
    }

    private static EntityZombie dummy(GameTestHelper h, Vec3d at) {
        EntityZombie z = new EntityZombie(h.getLevel());
        z.setNoAI(true);
        z.setPosition(at.x, at.y, at.z);
        z.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(1000);
        z.setHealth(1000);
        h.getLevel().spawnEntity(z);
        return z;
    }

    private static void motion(EntityPlayerMP p, double x, double y, double z) {
        p.motionX = x;
        p.motionY = y;
        p.motionZ = z;
    }

    private static void land(EntityPlayerMP p, Vec3d at) {
        p.setPosition(at.x, at.y, at.z);
        p.onGround = true;
        MeleeSlam.tick(p);
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void meleeOnlyAndRisingJump(GameTestHelper h) {
        Vec3d floor = arena(h);
        EntityPlayerMP p = actor(h, floor, WeaponTrait.PENNANT);
        p.rotationPitch = 24.99F;
        h.assertTrue(!MeleeSlam.canStart(p), "视角过平仍能下击");
        p.rotationPitch = 25;
        p.setActiveHand(EnumHand.MAIN_HAND);
        h.assertTrue(!MeleeSlam.start(p), "右键蓄力时不能下击");
        p.resetActiveHand();
        p.capabilities.isFlying = true;
        h.assertTrue(!MeleeSlam.start(p), "飞行中不能下击");
        p.capabilities.isFlying = false;
        p.setNoGravity(true);
        h.assertTrue(!MeleeSlam.start(p), "无重力状态不能下击");
        p.setNoGravity(false);
        p.setHeldItem(EnumHand.OFF_HAND, weapon(WeaponTrait.KUVA_SHILDEG));
        p.setHeldItem(EnumHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        h.assertTrue(!MeleeSlam.start(p), "不应靠副手武器或普通剑触发");
        p.setHeldItem(EnumHand.OFF_HAND, ItemStack.EMPTY);
        for (WeaponTrait trait : WeaponTrait.values()) {
            p.setHeldItem(EnumHand.MAIN_HAND, weapon(trait));
            motion(p, 0, .32, 0);
            h.assertTrue(MeleeSlam.canStart(p) && MeleeSlam.start(p), "离地上升应能触发 " + trait);
            h.assertTrue(MeleeSlam.active(p) && MeleeSlam.protects(p) && !MeleeSlam.start(p), "俯冲状态或重复触发错误");
            Vec3d v = new Vec3d(p.motionX, p.motionY, p.motionZ);
            Vec3d flat = new Vec3d(p.getLookVec().x, 0, p.getLookVec().z).normalize();
            Vec3d vFlat = new Vec3d(v.x, 0, v.z);
            // 对着准星落点斜冲，水平分量顺着视线
            h.assertTrue(v.y < 0 && (vFlat.lengthSquared() < 1e-4 || vFlat.normalize().dotProduct(flat) > .9),
                    "速度应朝准星落点斜向下");
            MeleeSlam.clear(p);
            h.assertTrue(!MeleeSlam.active(p) && !MeleeSlam.protects(p), "清理后仍免摔伤");
        }
        p.setPosition(floor.x, floor.y, floor.z);
        h.assertTrue(!MeleeSlam.start(p), "脚仍在地上，不能只凭离地标志触发");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void abortOnSwapTimeoutAndDiscontinuity(GameTestHelper h) {
        Vec3d floor = arena(h);
        EntityPlayerMP p = actor(h, floor, WeaponTrait.REAPER_PRIME);
        EntityZombie z = dummy(h, floor.add(new Vec3d(1, 0, 0)));
        p.fallDistance = 6;
        h.assertTrue(MeleeSlam.start(p), "替换测试未启动");
        p.setHeldItem(EnumHand.MAIN_HAND, p.getHeldItemMainhand().copy());
        h.assertTrue(!MeleeSlam.protects(p), "同类不同物品不能继承保护");
        MeleeSlam.tick(p);
        h.assertTrue(!MeleeSlam.active(p) && p.fallDistance == 6, "中断不能抹去已有落差");
        MeleeSlam.clear(p);
        int oldSlot = p.inventory.currentItem;
        int other = (oldSlot + 1) % 9;
        h.assertTrue(MeleeSlam.start(p), "换槽测试未启动");
        p.inventory.currentItem = other;
        MeleeSlam.tick(p);
        p.inventory.currentItem = oldSlot;
        h.assertTrue(!MeleeSlam.active(p), "换槽未中断");
        MeleeSlam.clear(p);
        h.assertTrue(MeleeSlam.start(p), "超时测试未启动");
        p.ticksExisted += 60;
        h.assertTrue(!MeleeSlam.protects(p), "超时后仍免摔伤");
        MeleeSlam.tick(p);
        MeleeSlam.clear(p);
        h.assertTrue(MeleeSlam.start(p), "位移测试未启动");
        land(p, floor.add(new Vec3d(3, 0, 0)));
        h.assertTrue(!MeleeSlam.active(p) && !MeleeSlam.protects(p) && z.getHealth() == 1000, "异常位移不应触发范围伤害");
        MeleeSlam.clear(p);
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void partialBlockLandingAndRecovery(GameTestHelper h) {
        Vec3d floor = arena(h);
        BlockPos c = KuvaTestKit.center(h);
        h.setBlock(c.up(), Blocks.STONE_SLAB.getDefaultState());
        EntityPlayerMP p = actor(h, floor, WeaponTrait.PRISMA_VERITUX);
        EntityZombie near = dummy(h, floor.add(new Vec3d(1.65, 0, 0)));
        EntityZombie far = dummy(h, floor.add(new Vec3d(-3.8, 0, 0)));
        h.assertTrue(MeleeSlam.start(p), "棱晶真理巨剑下击未启动");
        p.setPosition(floor.x, floor.y + 1.12, floor.z);
        MeleeSlam.tick(p);
        h.assertTrue(MeleeSlam.active(p) && near.getHealth() == 1000, "离地时不应提前打击");
        p.setPosition(floor.x, floor.y + .5, floor.z);
        p.onGround = true;
        h.assertTrue(MeleeSlam.protects(p), "半砖支撑时应暂时免摔伤");
        MeleeSlam.tick(p);
        float hit = near.getHealth();
        h.assertTrue(hit < 1000 && far.getHealth() < 1000 && hit < far.getHealth(), "重型范围或距离衰减错误");
        h.assertTrue(!MeleeSlam.active(p) && !MeleeSlam.protects(p), "触地后未解除保护");
        near.hurtResistantTime = 0;
        MeleeSlam.tick(p);
        h.assertTrue(near.getHealth() == hit, "同一落点被重复结算");
        h.assertTrue(h.getLevel().getBlockState(h.absolutePos(c.up())).getBlock() == Blocks.STONE_SLAB, "不得破坏落地点");
        p.setHeldItem(EnumHand.MAIN_HAND, weapon(WeaponTrait.MACHETE));
        p.setPosition(floor.x, floor.y + 2, floor.z);
        p.onGround = false;
        p.ticksExisted += 9;
        h.assertTrue(!MeleeSlam.start(p), "换武器绕过了恢复期");
        p.ticksExisted++;
        h.assertTrue(MeleeSlam.start(p), "恢复后应允许再次起手");
        float farHit = far.getHealth();
        far.hurtResistantTime = 0;
        land(p, floor.add(new Vec3d(0, .5, 0)));
        h.assertTrue(far.getHealth() == farHit, "轻武器不应覆盖重武器外圈");
        MeleeSlam.clear(p);
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void supportSightAndProtectedTargets(GameTestHelper h) {
        Vec3d floor = arena(h);
        EntityPlayerMP p = actor(h, floor, WeaponTrait.KUVA_SHILDEG);
        EntityZombie visible = dummy(h, floor.add(new Vec3d(1.5, 0, 0)));
        h.assertTrue(MeleeSlam.start(p), "支撑测试未启动");
        land(p, floor.add(new Vec3d(0, .85, 0)));
        h.assertTrue(visible.getHealth() == 1000 && !MeleeSlam.protects(p), "脚下悬空时伪造落地不应生效");
        MeleeSlam.clear(p);
        p.setPosition(floor.x, floor.y + 2, floor.z);
        p.onGround = false;
        EntityZombie blocked = dummy(h, floor.add(new Vec3d(0, 0, 2.7)));
        BlockPos wall = new BlockPos(floor.add(new Vec3d(0, 0, 1)));
        h.getLevel().setBlockState(wall, Blocks.STONE.getDefaultState());
        h.getLevel().setBlockState(wall.up(), Blocks.STONE.getDefaultState());
        EntityZombie ally = dummy(h, floor.add(new Vec3d(-1.6, 0, 0)));
        EntityWolf pet = new EntityWolf(h.getLevel());
        pet.setTamedBy(p);
        Vec3d petAt = floor.add(new Vec3d(1, 0, -1));
        pet.setPosition(petAt.x, petAt.y, petAt.z);
        h.getLevel().spawnEntity(pet);
        KuvaLarvlingEntity larva = (KuvaLarvlingEntity) KuvaLichEntities.KUVA_LARVLING.get().newInstance(h.getLevel());
        KuvaMasterEntity master = (KuvaMasterEntity) KuvaLichEntities.KUVA_MASTER.get().newInstance(h.getLevel());
        larva.setPosition(floor.x - 1, floor.y, floor.z - 1);
        master.setPosition(floor.x, floor.y, floor.z - 2.4);
        master.setMercyState(MercyState.DOWNED);
        h.getLevel().spawnEntity(larva);
        h.getLevel().spawnEntity(master);
        float petHealth = pet.getHealth(), larvaHealth = larva.getHealth(), masterHealth = master.getHealth();
        Scoreboard board = h.getLevel().getScoreboard();
        String teamName = "kl_slam_" + p.getEntityId();
        ScorePlayerTeam team = board.createTeam(teamName);
        try {
            board.addPlayerToTeam(p.getName(), teamName);
            board.addPlayerToTeam(ally.getCachedUniqueIdString(), teamName);
            h.assertTrue(MeleeSlam.start(p), "目标排除测试未启动");
            land(p, floor);
            h.assertTrue(visible.getHealth() < 1000 && blocked.getHealth() == 1000, "可见目标或隔墙排除错误");
            h.assertTrue(ally.getHealth() == 1000 && pet.getHealth() == petHealth, "误伤队友或宠物");
            h.assertTrue(larva.getHealth() == larvaHealth && master.getHealth() == masterHealth, "误伤幼体或倒地玄骸");
        } finally {
            board.removeTeam(team);
            MeleeSlam.clear(p);
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = LIMIT)
    public static void uncappedPowerAndSharedBudget(GameTestHelper h) {
        Vec3d floor = arena(h);
        EntityPlayerMP p = actor(h, floor, WeaponTrait.ARCA_TITRON);
        KuvaTestKit.override(ModConfig.KUVA_LICH.splashMaxTargets, 1);
        p.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(400);
        EntityZombie first = dummy(h, floor.add(new Vec3d(1, 0, 0)));
        EntityZombie second = dummy(h, floor.add(new Vec3d(-2.5, 0, 0)));
        h.assertTrue(MeleeSlam.start(p), "高攻击力下击未启动");
        land(p, floor);
        h.assertTrue(first.isEntityAlive() && first.getHealth() < 600 && second.getHealth() == 1000,
                "伤害没有随攻击力增长，或没有按距离共用附伤名额");
        h.assertTrue(!WeaponCombatHandler.secondaryHit(p, second, 5), "附伤限额未生效");
        h.assertTrue(!WeaponCombatHandler.isApplyingSplash() && WeaponCombatHandler.splashMainTarget() == null, "附伤状态残留");
        MeleeSlam.clear(p);
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void diveFollowsCrosshairWithinReach(GameTestHelper h) {
        Vec3d floor = arena(h);
        EntityPlayerMP p = actor(h, floor.add(new Vec3d(-3.5, 0, 0)), WeaponTrait.GRAM_PRIME);
        p.setPosition(floor.x - 3.5, floor.y + 1.5, floor.z);
        p.rotationYaw = -90;
        p.rotationPitch = 40;
        h.assertTrue(MeleeSlam.start(p), "斜向下击未启动");
        Vec3d v = new Vec3d(p.motionX, p.motionY, p.motionZ);
        h.assertTrue(v.x > 1 && v.y < 0 && Math.abs(v.z) < .05, "应顺着准星斜向冲下 " + v);
        h.assertTrue(Math.abs(v.lengthVector() - MeleeSlam.SPEED) < .01, "俯冲速度异常 " + v.lengthVector());
        MeleeSlam.clear(p);

        p.setPosition(floor.x - 3.5, floor.y + 1.2, floor.z);
        h.assertTrue(!MeleeSlam.canStart(p), "原地小跳的落差不应发动下击");

        p.setPosition(floor.x - 3.5, floor.y + 1.5, floor.z);
        p.rotationPitch = 25;
        BlockPos wall = new BlockPos(floor.add(new Vec3d(-1, 0, 0)));
        h.getLevel().setBlockState(wall, Blocks.STONE.getDefaultState());
        h.getLevel().setBlockState(wall.up(), Blocks.STONE.getDefaultState());
        h.getLevel().setBlockState(wall.up(2), Blocks.STONE.getDefaultState());
        MeleeSlam.Plan plan = MeleeSlam.plan(p);
        h.assertTrue(plan.target().x < wall.getX() && !plan.ground(), "落点应停在墙前 " + plan.target());
        p.rotationPitch = 26;
        Vec3d far = MeleeSlam.plan(p).target();
        h.assertTrue(far.distanceTo(p.getPositionVector()) <= MeleeSlam.MAX_REACH + 1e-6, "超出最大位移");
        h.succeed();
    }

    @AfterBatch(batch = BATCH)
    public static void afterBatch(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    @AfterBatch(batch = LIMIT)
    public static void afterLimit(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }
}
