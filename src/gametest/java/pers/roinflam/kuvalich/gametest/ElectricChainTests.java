package pers.roinflam.kuvalich.gametest;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.dynamicattribute.DynamicAttributeManager;
import pers.roinflam.kuvalich.dynamicattribute.DynamicAttributes;
import pers.roinflam.kuvalich.init.KuvaLichItems;
import pers.roinflam.kuvalich.mc112test.AfterBatch;
import pers.roinflam.kuvalich.mc112test.GameTest;
import pers.roinflam.kuvalich.mc112test.GameTestHelper;
import pers.roinflam.kuvalich.mc112test.GameTestHolder;
import pers.roinflam.kuvalich.mc112test.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.module.weapon.ElectricChain;
import pers.roinflam.kuvalich.module.weapon.WeaponCombatHandler;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.ArrayList;
import java.util.List;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/** 电击连锁：连谁不连谁、旁边的不麻痹、名额、半秒限一次、结算途中有目标死掉或被移除 */
@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public class ElectricChainTests {

    private static final String BATCH = "electricChain";
    private static final float HP = 200.0F;
    private static final Vec3d CENTER = new Vec3d(1.5D, 3.0D, 1.5D);

    private static <T extends EntityLiving> T put(GameTestHelper h, T mob, double dx, double dy, double dz) {
        Vec3d at = h.absoluteVec(CENTER.addVector(dx, dy, dz));
        mob.setLocationAndAngles(at.x, at.y, at.z, 0.0F, 0.0F);
        mob.setNoAI(true);
        mob.setNoGravity(true);
        mob.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(HP);
        mob.setHealth(HP);
        h.getLevel().spawnEntity(mob);
        return mob;
    }

    private static EntityZombie zombie(GameTestHelper h, double dx, double dz) {
        return put(h, new EntityZombie(h.getLevel()), dx, 0.0D, dz);
    }

    private static EntityPlayerMP player(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        Vec3d away = h.absoluteVec(new Vec3d(1.5D, 3.0D, 30.0D));
        p.setPositionAndUpdate(away.x, away.y, away.z);
        return p;
    }

    /** 同组的测试在同一刻跑、共用一份配置，要在真正开测时再设，不然会拿到别的测试改过的值 */
    private static void tune() {
        KuvaTestKit.override(ModConfig.KUVA_LICH.electricChainTargets, 4);
        KuvaTestKit.override(ModConfig.KUVA_LICH.electricChainRadius, 3.0D);
        KuvaTestKit.override(ModConfig.KUVA_LICH.electricChainDamage, 0.5D);
        KuvaTestKit.override(ModConfig.KUVA_LICH.splashMaxTargets, 16);
    }

    private static boolean hurt(EntityLivingBase e) {
        return e.getHealth() < e.getMaxHealth();
    }

    private static boolean paralyzed(EntityLivingBase e) {
        return DynamicAttributeManager.has(e, DynamicAttributes.ELECTRICITY_PARALYSIS);
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 100)
    public static void chainOnlyHitsEnemies(GameTestHelper h) {
        EntityPlayerMP p = player(h);
        h.runAfterDelay(2, () -> {
            tune();
            KuvaTestKit.override(ModConfig.KUVA_LICH.electricChainTargets, 16);
            EntityZombie main = zombie(h, 0, 0);
            EntityZombie enemy = zombie(h, 2.0D, 0);
            EntityZombie far = zombie(h, 3.8D, 0);
            EntityZombie teammate = zombie(h, 1.2D, 1.2D);
            Scoreboard board = h.getLevel().getScoreboard();
            ScorePlayerTeam team = board.createTeam("kl_chain_test");
            List<EntityLiving> spared = new ArrayList<>();
            try {
                board.addPlayerToTeam(p.getName(), team.getName());
                board.addPlayerToTeam(teammate.getCachedUniqueIdString(), team.getName());
                EntityWolf wolf = put(h, new EntityWolf(h.getLevel()), 0, 0, 1.2D);
                wolf.setTamedBy(p);
                spared.add(teammate);
                spared.add(wolf);
                spared.add(put(h, new EntityPig(h.getLevel()), 0, 0, -1.2D));
                spared.add(put(h, new EntityVillager(h.getLevel()), -1.2D, 0, 0));
                spared.add(put(h, new EntityIronGolem(h.getLevel()), -1.8D, 0, 1.8D));
                spared.add(put(h, new EntityEnderman(h.getLevel()), 1.5D, 0, -1.5D));
                spared.add(put(h, new EntityPigZombie(h.getLevel()), -1.5D, 0, -1.5D));
                float[] before = new float[spared.size()];
                for (int i = 0; i < before.length; i++) before[i] = spared.get(i).getHealth();
                ElectricChain.spread(p, main, 20.0F, 30.0F);
                for (int i = 0; i < before.length; i++) {
                    EntityLiving mob = spared.get(i);
                    h.assertTrue(mob.getHealth() == before[i] && !paralyzed(mob), "不该连到 " + mob.getName());
                }
                h.assertTrue(hurt(enemy) && !paralyzed(enemy), "旁边的僵尸该挨电，但不麻痹");
                h.assertTrue(HP - enemy.getHealth() <= 15.0F, "连带是电击的一半，亡灵再乘 1.5");
                h.assertTrue(!hurt(far), "超出范围的不该连到，离被连到的再近也不接力");
                h.assertTrue(!hurt(main), "连锁不该折回主目标");
                h.assertTrue(!WeaponCombatHandler.isApplyingSplash(), "重入标记要清掉");
            } finally {
                board.removeTeam(team);
                spared.forEach(EntityLiving::setDead);
                main.setDead();
                enemy.setDead();
                far.setDead();
            }
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 100)
    public static void chainIsCappedAndThrottled(GameTestHelper h) {
        EntityPlayerMP p = player(h);
        h.runAfterDelay(2, () -> {
            tune();
            EntityZombie main = zombie(h, 0, 0);
            List<EntityZombie> crowd = new ArrayList<>();
            for (int i = 0; i < 10; i++) {
                double a = i * Math.PI / 5;
                crowd.add(zombie(h, Math.cos(a) * 2.2D, Math.sin(a) * 2.2D));
            }
            ElectricChain.spread(p, main, 20.0F, 30.0F);
            long first = crowd.stream().filter(ElectricChainTests::hurt).count();
            h.assertTrue(first == 4, "上限 4 个，实际连了 " + first);
            float total = (float) crowd.stream().mapToDouble(EntityLivingBase::getHealth).sum();
            for (int i = 0; i < 30; i++) ElectricChain.spread(p, main, 40.0F, 60.0F);
            float again = (float) crowd.stream().mapToDouble(EntityLivingBase::getHealth).sum();
            h.assertTrue(again == total, "半秒内再触发不该再起链");
            crowd.forEach(EntityZombie::setDead);
            main.setDead();

            // 共用溅射名额：本刻已经用掉 4 个，上限 5 时只剩 1 个
            KuvaTestKit.override(ModConfig.KUVA_LICH.splashMaxTargets, 5);
            EntityZombie next = zombie(h, 0, 0);
            List<EntityZombie> rest = Compat.listOf(zombie(h, 1.5D, 0), zombie(h, -1.5D, 0), zombie(h, 0, 1.5D));
            ElectricChain.spread(p, next, 20.0F, 30.0F);
            long left = rest.stream().filter(ElectricChainTests::hurt).count();
            h.assertTrue(left == 1, "名额只剩 1 个，实际连了 " + left);
            rest.forEach(EntityZombie::setDead);
            next.setDead();
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 100)
    public static void chainNeverStartsFromItself(GameTestHelper h) {
        EntityPlayerMP p = player(h);
        h.runAfterDelay(2, () -> {
            tune();
            int[] nested = {0};
            EntityZombie main = zombie(h, 0, 0);
            EntityZombie other = zombie(h, 1.5D, 2.5D);
            // 挨链的那只在受击途中再触发一次电击，模拟别的模组转手造成伤害
            EntityZombie relay = put(h, new EntityZombie(h.getLevel()) {
                @Override
                public boolean attackEntityFrom(DamageSource source, float amount) {
                    if (nested[0]++ < 3) ElectricChain.spread(p, this, 20.0F, 30.0F);
                    return super.attackEntityFrom(source, amount);
                }
            }, 1.5D, 0.0D, 0.0D);
            KuvaTestKit.override(ModConfig.KUVA_LICH.electricChainTargets, 1);
            ElectricChain.spread(p, main, 20.0F, 30.0F);
            h.assertTrue(nested[0] == 1 && hurt(relay), "中间那只该只挨一下，实际 " + nested[0]);
            h.assertTrue(!hurt(other) && !hurt(main), "连带的伤害不该再起一条链");
            main.setDead();
            relay.setDead();
            other.setDead();
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 100)
    public static void chainSurvivesTargetsVanishing(GameTestHelper h) {
        EntityPlayerMP p = player(h);
        h.runAfterDelay(2, () -> {
            tune();
            EntityZombie main = zombie(h, 0, 0);
            EntityZombie removed = zombie(h, 2.0D, 0);
            EntityZombie killed = zombie(h, 2.5D, 0);
            EntityZombie last = zombie(h, 2.9D, 0);
            EntityZombie fragile = put(h, new EntityZombie(h.getLevel()) {
                @Override
                public void onDeath(DamageSource source) {
                    super.onDeath(source);
                    removed.setDead();
                    killed.setHealth(0.0F);
                }
            }, 1.0D, 0.0D, 0.0D);
            fragile.setHealth(1.0F);
            ElectricChain.spread(p, main, 20.0F, 30.0F);
            h.assertTrue(fragile.getHealth() <= 0, "最近的那只该被打死");
            h.assertTrue(removed.isDead && removed.getHealth() == HP, "已经移除的不该再结算");
            h.assertTrue(killed.getHealth() <= 0, "已经死掉的不该再结算");
            h.assertTrue(hurt(last), "后面还活着的照常连到");
            h.assertTrue(!WeaponCombatHandler.isApplyingSplash(), "重入标记要清掉");
            for (EntityZombie z : Compat.listOf(main, removed, killed, last, fragile)) z.setDead();
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 100)
    public static void chainStopsAtWalls(GameTestHelper h) {
        EntityPlayerMP p = player(h);
        h.runAfterDelay(2, () -> {
            tune();
            EntityZombie main = zombie(h, 0, 0);
            EntityZombie open = zombie(h, 0, 1.5D);
            EntityZombie behind = zombie(h, 2.8D, 0);
            BlockPos wall = new BlockPos(h.absoluteVec(CENTER.addVector(1.5D, 0, 0)));
            List<BlockPos> placed = new ArrayList<>();
            for (int y = -1; y <= 3; y++) {
                for (int z = -4; z <= 4; z++) placed.add(wall.add(0, y, z));
            }
            placed.forEach(b -> h.getLevel().setBlockState(b, Blocks.STONE.getDefaultState()));
            ElectricChain.spread(p, main, 20.0F, 30.0F);
            boolean leaked = hurt(behind), reached = hurt(open);
            placed.forEach(b -> h.getLevel().setBlockState(b, Blocks.AIR.getDefaultState()));
            for (EntityZombie z : Compat.listOf(main, open, behind)) z.setDead();
            h.assertTrue(reached && !leaked, "墙后的不该连到，同侧的要连到");
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 100)
    public static void weaponHitStartsChain(GameTestHelper h) {
        EntityPlayerMP p = player(h);
        ItemStack gram = LogicGoldenTests.weapon(KuvaLichItems.GRAM_PRIME.get(), 1);
        NBTTagList cards = new NBTTagList();
        cards.appendTag(LogicGoldenTests.module(KuvaLichItems.ITEM_COMMON_MODULE.get(), "shocking_touch", "electricity", 500.0D, 0)
                .writeToNBT(new NBTTagCompound()));
        KuvaItemData.updateSub(gram, Reference.MOD_ID + "_weaponModules", t -> {
            t.setTag("modules", cards);
            t.setDouble("triggerChance", 5.0D);
        });
        p.setHeldItem(EnumHand.MAIN_HAND, gram);
        h.runAfterDelay(30, () -> {
            tune();
            EntityZombie main = zombie(h, 0, 0);
            boolean[] shocked = {false};
            EntityZombie beside = put(h, new EntityZombie(h.getLevel()) {
                @Override
                public boolean attackEntityFrom(DamageSource source, float amount) {
                    shocked[0] |= source == DamageSource.LIGHTNING_BOLT;
                    return super.attackEntityFrom(source, amount);
                }
            }, 2.8D, 0.0D, 0.0D);
            p.attackTargetEntityWithCurrentItem(main);
            boolean linked = paralyzed(main) && shocked[0] && !paralyzed(beside);
            main.setDead();
            beside.setDead();
            h.assertTrue(linked, "武器打出电击后该连到旁边的僵尸");
            h.succeed();
        });
    }

    @AfterBatch(batch = BATCH)
    public static void afterBatch(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }
}
