package pers.roinflam.kuvalich.gametest;

import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.base.item.AbstractModule;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.init.KuvaLichItems;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.KuvaStackIO;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SplashLimitTests {

    private static final String BATCH = "kl_splash_limit";
    private static final int CROWD = 200;
    private static final int CAP = 16;
    private static final int ROUNDS = 3;
    private static final float HP = 1000.0F;
    private static final float HIT = 10.0F;
    private static final Vec3 CENTER = new Vec3(1.5D, 2.0D, 1.5D);

    private SplashLimitTests() {
    }

    /** 面板 ×3、不暴击不触发元素，再插一张爆炸半径卡；0 级卡的数值会按等级打折，给大一点保证罩住整群 */
    private static ItemStack splashWeapon() {
        ItemStack s = new ItemStack(Items.BOW);
        CompoundTag base = new CompoundTag();
        base.putDouble("damage", 3.0D);
        base.putDouble("criticalStrikeProbability", 0.0D);
        base.putDouble("criticalStrikeMultiplier", 1.0D);
        base.putDouble("triggerChance", 0.0D);
        ListTag list = new ListTag();
        ItemStack card = new ItemStack(KuvaLichItems.ITEM_COMMON_MODULE.get());
        AbstractModule.setType(card, "pressure_point");
        AbstractModule.addAttributes(card, "bursting_radius", 40.0D);
        list.add(KuvaStackIO.save(card, KuvaTestKit.registries()));
        for (int i = 1; i < 8; i++) {
            list.add(new CompoundTag());
        }
        base.put("modules", list);
        KuvaItemData.update(s, t -> t.put(Reference.MOD_ID + "_weaponModules", base));
        return s;
    }

    private static Pig pig(GameTestHelper h, Vec3 at) {
        Pig pig = h.spawn(EntityType.PIG, at);
        pig.setNoAi(true);
        pig.setNoGravity(true);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HP);
        pig.setHealth(HP);
        return pig;
    }

    private static List<Pig> crowd(GameTestHelper h) {
        List<Pig> out = new ArrayList<>();
        int side = (int) Math.ceil(Math.sqrt(CROWD / 2.0D));
        for (int i = 0; out.size() < CROWD; i++) {
            int layer = i / (side * side);
            int x = i % side;
            int z = (i / side) % side;
            double dx = (x - (side - 1) / 2.0D) * 0.7D;
            double dz = (z - (side - 1) / 2.0D) * 0.7D;
            if (Math.abs(dx) < 0.3D && Math.abs(dz) < 0.3D) {
                continue;
            }
            out.add(pig(h, CENTER.add(dx, layer * 1.2D, dz)));
        }
        return out;
    }

    private static DamageSource arrowFrom(GameTestHelper h, ServerPlayer p) {
        return p.damageSources().arrow(new Arrow(h.getLevel(), p, new ItemStack(Items.ARROW), null), p);
    }

    private static List<Pig> hurtOnes(List<Pig> crowd) {
        List<Pig> out = new ArrayList<>();
        for (Pig pig : crowd) {
            if (pig.getHealth() < HP) {
                out.add(pig);
            }
        }
        return out;
    }

    private static void clear(Pig main, List<Pig> crowd) {
        main.discard();
        crowd.forEach(Pig::discard);
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 200)
    public static void splashTargetLimit(GameTestHelper h) {
        List<ServerPlayer> shooters = new ArrayList<>();
        for (int i = 0; i < ROUNDS * 2 + 2; i++) {
            ServerPlayer p = KuvaTestKit.player(h);
            p.setItemInHand(InteractionHand.MAIN_HAND, splashWeapon());
            // 测试玩家默认站在结构中间，会被溅射算进去
            Vec3 away = h.absoluteVec(new Vec3(1.5D + i * 2.0D, 2.0D, 40.0D));
            p.teleportTo(h.getLevel(), away.x, away.y, away.z, 0.0F, 0.0F);
            shooters.add(p);
        }
        h.runAfterDelay(2, () -> {
            int shooter = 0;
            long[] unlimited = new long[ROUNDS];
            long[] capped = new long[ROUNDS];
            for (int r = 0; r < ROUNDS; r++) {
                // 不限制：周围每只都挨一下
                KuvaTestKit.override(ModConfig.KUVA_LICH.splashMaxTargets, 0);
                Pig main = pig(h, CENTER);
                List<Pig> crowd = crowd(h);
                long t0 = System.nanoTime();
                main.hurt(arrowFrom(h, shooters.get(shooter++)), HIT);
                unlimited[r] = System.nanoTime() - t0;
                h.assertTrue(main.getHealth() < HP, "主目标应当挨打");
                int hurt = hurtOnes(crowd).size();
                h.assertTrue(hurt == CROWD, "不限制时周围 " + CROWD + " 只都该挨溅射，实际 " + hurt);
                clear(main, crowd);

                KuvaTestKit.override(ModConfig.KUVA_LICH.splashMaxTargets, CAP);
                main = pig(h, CENTER);
                crowd = crowd(h);
                ServerPlayer p = shooters.get(shooter++);
                t0 = System.nanoTime();
                main.hurt(arrowFrom(h, p), HIT);
                capped[r] = System.nanoTime() - t0;
                List<Pig> hit = hurtOnes(crowd);
                h.assertTrue(hit.size() == CAP, "上限 " + CAP + " 时应只打 " + CAP + " 只，实际 " + hit.size());
                Pig center = main;
                double far = hit.stream().mapToDouble(e -> e.distanceToSqr(center)).max().orElse(0);
                double nearMissed = crowd.stream().filter(e -> !hit.contains(e))
                        .mapToDouble(e -> e.distanceToSqr(center)).min().orElse(Double.MAX_VALUE);
                h.assertTrue(far <= nearMissed + 1.0E-6, "应当先打近的：打到的最远 " + far + "，没打到的最近 " + nearMissed);

                // 同一刻同一人再打另一只：名额已经用完，周围不再多挨
                if (r == 0) {
                    Pig second = pig(h, CENTER.add(0.0D, 3.0D, 0.0D));
                    second.hurt(arrowFrom(h, p), HIT);
                    h.assertTrue(second.getHealth() < HP, "第二只主目标照常挨打");
                    int after = hurtOnes(crowd).size();
                    h.assertTrue(after == CAP, "同一刻名额用完后不该再溅射，实际挨打的变成 " + after);
                    second.discard();
                }
                clear(main, crowd);
            }

            // 受击无敌：不限制，先打一轮，同一刻换个人用同样的伤害再打另一只，周围血量不变
            KuvaTestKit.override(ModConfig.KUVA_LICH.splashMaxTargets, 0);
            Pig main = pig(h, CENTER);
            List<Pig> crowd = crowd(h);
            main.hurt(arrowFrom(h, shooters.get(shooter++)), HIT);
            float[] before = new float[crowd.size()];
            for (int i = 0; i < crowd.size(); i++) {
                before[i] = crowd.get(i).getHealth();
            }
            Pig second = pig(h, CENTER.add(0.0D, 3.0D, 0.0D));
            long t0 = System.nanoTime();
            second.hurt(arrowFrom(h, shooters.get(shooter)), HIT);
            long invulnerable = System.nanoTime() - t0;
            for (int i = 0; i < crowd.size(); i++) {
                h.assertTrue(crowd.get(i).getHealth() == before[i], "受击无敌里同样的伤害打不进去");
            }
            second.discard();
            clear(main, crowd);

            LogUtil.info("[splash-bench] " + CROWD + " 只围着：不限制 " + ms(unlimited)
                    + " | 上限 " + CAP + " " + ms(capped) + " | 全员受击无敌再打一下 " + String.format("%.2f", invulnerable / 1.0E6) + " ms");
            h.succeed();
        });
    }

    private static String ms(long[] ns) {
        StringBuilder sb = new StringBuilder();
        for (long n : ns) {
            sb.append(String.format("%.2f", n / 1.0E6)).append("ms ");
        }
        return sb.toString().trim();
    }

    @AfterBatch(batch = BATCH)
    public static void afterBatch(ServerLevel level) {
        KuvaTestKit.afterBatch(level);
    }
}
