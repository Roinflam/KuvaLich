package pers.roinflam.kuvalich.gametest;

import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.dynamicattribute.DynamicAttributeManager;
import pers.roinflam.kuvalich.dynamicattribute.DynamicAttributes;
import pers.roinflam.kuvalich.init.KuvaLichItems;
import pers.roinflam.kuvalich.module.weapon.ElectricChain;
import pers.roinflam.kuvalich.module.weapon.WeaponCombatHandler;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.KuvaStackIO;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.ArrayList;
import java.util.List;

/** 电击连锁：连谁不连谁、旁边的不麻痹、名额、半秒限一次、结算途中有目标死掉或被移除 */
@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public class ElectricChainTests {

    private static final String BATCH = "electricChain";
    private static final float HP = 200.0F;
    private static final Vec3 CENTER = new Vec3(1.5D, 3.0D, 1.5D);

    private static <T extends Mob> T put(GameTestHelper h, T mob, double dx, double dy, double dz) {
        Vec3 at = h.absoluteVec(CENTER.add(dx, dy, dz));
        mob.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HP);
        mob.setHealth(HP);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static Zombie zombie(GameTestHelper h, double dx, double dz) {
        return put(h, new Zombie(h.getLevel()), dx, 0.0D, dz);
    }

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        Vec3 away = h.absoluteVec(new Vec3(1.5D, 3.0D, 30.0D));
        p.teleportTo(h.getLevel(), away.x, away.y, away.z, 0.0F, 0.0F);
        return p;
    }

    /** 同组的测试在同一刻跑、共用一份配置，要在真正开测时再设，不然会拿到别的测试改过的值 */
    private static void tune() {
        KuvaTestKit.override(ModConfig.KUVA_LICH.electricChainTargets, 4);
        KuvaTestKit.override(ModConfig.KUVA_LICH.electricChainRadius, 3.0D);
        KuvaTestKit.override(ModConfig.KUVA_LICH.electricChainDamage, 0.5D);
        KuvaTestKit.override(ModConfig.KUVA_LICH.splashMaxTargets, 16);
    }

    private static boolean hurt(LivingEntity e) {
        return e.getHealth() < e.getMaxHealth();
    }

    private static boolean paralyzed(LivingEntity e) {
        return DynamicAttributeManager.has(e, DynamicAttributes.ELECTRICITY_PARALYSIS);
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 100)
    public static void chainOnlyHitsEnemies(GameTestHelper h) {
        ServerPlayer p = player(h);
        h.runAfterDelay(2, () -> {
            tune();
            KuvaTestKit.override(ModConfig.KUVA_LICH.electricChainTargets, 16);
            Zombie main = zombie(h, 0, 0);
            Zombie enemy = zombie(h, 2.0D, 0);
            Zombie far = zombie(h, 3.8D, 0);
            Zombie teammate = zombie(h, 1.2D, 1.2D);
            var board = h.getLevel().getScoreboard();
            var team = board.addPlayerTeam("kuvalich_chain_test");
            List<Mob> spared = new ArrayList<>();
            try {
                board.addPlayerToTeam(p.getScoreboardName(), team);
                board.addPlayerToTeam(teammate.getScoreboardName(), team);
                TamableAnimal wolf = put(h, EntityType.WOLF.create(h.getLevel()), 0, 0, 1.2D);
                wolf.tame(p);
                spared.add(teammate);
                spared.add(wolf);
                spared.add(put(h, EntityType.PIG.create(h.getLevel()), 0, 0, -1.2D));
                spared.add(put(h, EntityType.VILLAGER.create(h.getLevel()), -1.2D, 0, 0));
                spared.add(put(h, EntityType.IRON_GOLEM.create(h.getLevel()), -1.8D, 0, 1.8D));
                spared.add(put(h, EntityType.ENDERMAN.create(h.getLevel()), 1.5D, 0, -1.5D));
                spared.add(put(h, EntityType.ZOMBIFIED_PIGLIN.create(h.getLevel()), -1.5D, 0, -1.5D));
                float[] before = new float[spared.size()];
                for (int i = 0; i < before.length; i++) before[i] = spared.get(i).getHealth();
                ElectricChain.spread(p, main, 20.0F, 30.0F);
                for (int i = 0; i < before.length; i++) {
                    Mob mob = spared.get(i);
                    h.assertTrue(mob.getHealth() == before[i] && !paralyzed(mob), "不该连到 " + mob.getType().toShortString());
                }
                h.assertTrue(hurt(enemy) && !paralyzed(enemy), "旁边的僵尸该挨电，但不麻痹");
                h.assertTrue(HP - enemy.getHealth() <= 15.0F, "连带是电击的一半，亡灵再乘 1.5");
                h.assertTrue(!hurt(far), "超出范围的不该连到，离被连到的再近也不接力");
                h.assertTrue(!hurt(main), "连锁不该折回主目标");
                h.assertTrue(!WeaponCombatHandler.isApplyingSplash(), "重入标记要清掉");
            } finally {
                board.removePlayerTeam(team);
                spared.forEach(Mob::discard);
                main.discard();
                enemy.discard();
                far.discard();
            }
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 100)
    public static void chainIsCappedAndThrottled(GameTestHelper h) {
        ServerPlayer p = player(h);
        h.runAfterDelay(2, () -> {
            tune();
            Zombie main = zombie(h, 0, 0);
            List<Zombie> crowd = new ArrayList<>();
            for (int i = 0; i < 10; i++) {
                double a = i * Math.PI / 5;
                crowd.add(zombie(h, Math.cos(a) * 2.2D, Math.sin(a) * 2.2D));
            }
            ElectricChain.spread(p, main, 20.0F, 30.0F);
            long first = crowd.stream().filter(ElectricChainTests::hurt).count();
            h.assertTrue(first == 4, "上限 4 个，实际连了 " + first);
            float total = (float) crowd.stream().mapToDouble(LivingEntity::getHealth).sum();
            for (int i = 0; i < 30; i++) ElectricChain.spread(p, main, 40.0F, 60.0F);
            float again = (float) crowd.stream().mapToDouble(LivingEntity::getHealth).sum();
            h.assertTrue(again == total, "半秒内再触发不该再起链");
            crowd.forEach(Zombie::discard);
            main.discard();

            // 共用溅射名额：本刻已经用掉 4 个，上限 5 时只剩 1 个
            KuvaTestKit.override(ModConfig.KUVA_LICH.splashMaxTargets, 5);
            Zombie next = zombie(h, 0, 0);
            List<Zombie> rest = List.of(zombie(h, 1.5D, 0), zombie(h, -1.5D, 0), zombie(h, 0, 1.5D));
            ElectricChain.spread(p, next, 20.0F, 30.0F);
            long left = rest.stream().filter(ElectricChainTests::hurt).count();
            h.assertTrue(left == 1, "名额只剩 1 个，实际连了 " + left);
            rest.forEach(Zombie::discard);
            next.discard();
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 100)
    public static void chainNeverStartsFromItself(GameTestHelper h) {
        ServerPlayer p = player(h);
        h.runAfterDelay(2, () -> {
            tune();
            int[] nested = {0};
            Zombie main = zombie(h, 0, 0);
            Zombie other = zombie(h, 1.5D, 2.5D);
            // 挨链的那只在受击途中再触发一次电击，模拟别的模组转手造成伤害
            Zombie relay = put(h, new Zombie(h.getLevel()) {
                @Override
                public boolean hurt(DamageSource source, float amount) {
                    if (nested[0]++ < 3) ElectricChain.spread(p, this, 20.0F, 30.0F);
                    return super.hurt(source, amount);
                }
            }, 1.5D, 0.0D, 0.0D);
            KuvaTestKit.override(ModConfig.KUVA_LICH.electricChainTargets, 1);
            ElectricChain.spread(p, main, 20.0F, 30.0F);
            h.assertTrue(nested[0] == 1 && hurt(relay), "中间那只该只挨一下，实际 " + nested[0]);
            h.assertTrue(!hurt(other) && !hurt(main), "连带的伤害不该再起一条链");
            main.discard();
            relay.discard();
            other.discard();
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 100)
    public static void chainSurvivesTargetsVanishing(GameTestHelper h) {
        ServerPlayer p = player(h);
        h.runAfterDelay(2, () -> {
            tune();
            Zombie main = zombie(h, 0, 0);
            Zombie removed = zombie(h, 2.0D, 0);
            Zombie killed = zombie(h, 2.5D, 0);
            Zombie last = zombie(h, 2.9D, 0);
            Zombie fragile = put(h, new Zombie(h.getLevel()) {
                @Override
                public void die(DamageSource source) {
                    super.die(source);
                    removed.discard();
                    killed.setHealth(0.0F);
                }
            }, 1.0D, 0.0D, 0.0D);
            fragile.setHealth(1.0F);
            ElectricChain.spread(p, main, 20.0F, 30.0F);
            h.assertTrue(fragile.isDeadOrDying(), "最近的那只该被打死");
            h.assertTrue(removed.isRemoved() && removed.getHealth() == HP, "已经移除的不该再结算");
            h.assertTrue(killed.isDeadOrDying(), "已经死掉的不该再结算");
            h.assertTrue(hurt(last), "后面还活着的照常连到");
            h.assertTrue(!WeaponCombatHandler.isApplyingSplash(), "重入标记要清掉");
            for (Zombie z : List.of(main, removed, killed, last, fragile)) z.discard();
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 100)
    public static void chainStopsAtWalls(GameTestHelper h) {
        ServerPlayer p = player(h);
        h.runAfterDelay(2, () -> {
            tune();
            Zombie main = zombie(h, 0, 0);
            Zombie open = zombie(h, 0, 1.5D);
            Zombie behind = zombie(h, 2.8D, 0);
            var wall = net.minecraft.core.BlockPos.containing(h.absoluteVec(CENTER.add(1.5D, 0, 0)));
            List<net.minecraft.core.BlockPos> placed = new ArrayList<>();
            for (int y = -1; y <= 3; y++) {
                for (int z = -4; z <= 4; z++) placed.add(wall.offset(0, y, z));
            }
            placed.forEach(b -> h.getLevel().setBlockAndUpdate(b, Blocks.STONE.defaultBlockState()));
            ElectricChain.spread(p, main, 20.0F, 30.0F);
            boolean leaked = hurt(behind), reached = hurt(open);
            placed.forEach(b -> h.getLevel().setBlockAndUpdate(b, Blocks.AIR.defaultBlockState()));
            for (Zombie z : List.of(main, open, behind)) z.discard();
            h.assertTrue(reached && !leaked, "墙后的不该连到，同侧的要连到");
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 100)
    public static void weaponHitStartsChain(GameTestHelper h) {
        ServerPlayer p = player(h);
        ItemStack gram = LogicGoldenTests.weapon(KuvaLichItems.GRAM_PRIME.get(), 1);
        ListTag cards = new ListTag();
        cards.add(KuvaStackIO.save(LogicGoldenTests.module(KuvaLichItems.ITEM_COMMON_MODULE.get(), "shocking_touch", "electricity", 500.0D, 0),
                h.getLevel().registryAccess()));
        KuvaItemData.updateSub(gram, Reference.MOD_ID + "_weaponModules", t -> {
            t.put("modules", cards);
            t.putDouble("triggerChance", 5.0D);
        });
        p.setItemInHand(InteractionHand.MAIN_HAND, gram);
        h.runAfterDelay(30, () -> {
            tune();
            Zombie main = zombie(h, 0, 0);
            boolean[] shocked = {false};
            Zombie beside = put(h, new Zombie(h.getLevel()) {
                @Override
                public boolean hurt(DamageSource source, float amount) {
                    shocked[0] |= source.is(DamageTypes.LIGHTNING_BOLT);
                    return super.hurt(source, amount);
                }
            }, 2.8D, 0.0D, 0.0D);
            p.attack(main);
            boolean linked = paralyzed(main) && shocked[0] && !paralyzed(beside);
            main.discard();
            beside.discard();
            h.assertTrue(linked, "武器打出电击后该连到旁边的僵尸");
            h.succeed();
        });
    }

    @AfterBatch(batch = BATCH)
    public static void afterBatch(ServerLevel level) {
        KuvaTestKit.afterBatch(level);
    }
}
