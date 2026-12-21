package pers.roinflam.kuvalich.gametest;

import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityTippedArrow;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import pers.roinflam.kuvalich.base.item.AbstractModule;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.init.KuvaLichItems;
import pers.roinflam.kuvalich.mc112test.AfterBatch;
import pers.roinflam.kuvalich.mc112test.GameTest;
import pers.roinflam.kuvalich.mc112test.GameTestHelper;
import pers.roinflam.kuvalich.mc112test.GameTestHolder;
import pers.roinflam.kuvalich.mc112test.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.ArrayList;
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
    private static final Vec3d CENTER = new Vec3d(1.5D, 2.0D, 1.5D);

    private SplashLimitTests() {
    }

    /** 面板 ×3、不暴击不触发元素，再插一张爆炸半径卡；0 级卡的数值会按等级打折，给大一点保证罩住整群 */
    private static ItemStack splashWeapon() {
        ItemStack s = new ItemStack(Items.BOW);
        NBTTagCompound base = new NBTTagCompound();
        base.setDouble("damage", 3.0D);
        base.setDouble("criticalStrikeProbability", 0.0D);
        base.setDouble("criticalStrikeMultiplier", 1.0D);
        base.setDouble("triggerChance", 0.0D);
        NBTTagList list = new NBTTagList();
        ItemStack card = new ItemStack(KuvaLichItems.ITEM_COMMON_MODULE.get());
        AbstractModule.setType(card, "pressure_point");
        AbstractModule.addAttributes(card, "bursting_radius", 40.0D);
        list.appendTag(card.writeToNBT(new NBTTagCompound()));
        for (int i = 1; i < 8; i++) {
            list.appendTag(ItemStack.EMPTY.writeToNBT(new NBTTagCompound()));
        }
        base.setTag("modules", list);
        KuvaItemData.update(s, t -> t.setTag(Reference.MOD_ID + "_weaponModules", base));
        return s;
    }

    private static EntityPig pig(GameTestHelper h, Vec3d at) {
        EntityPig pig = h.spawn(EntityPig.class, at);
        pig.setNoAI(true);
        pig.setNoGravity(true);
        pig.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(HP);
        pig.setHealth(HP);
        return pig;
    }

    private static List<EntityPig> crowd(GameTestHelper h) {
        List<EntityPig> out = new ArrayList<>();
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
            out.add(pig(h, CENTER.add(new Vec3d(dx, layer * 1.2D, dz))));
        }
        return out;
    }

    private static DamageSource arrowFrom(GameTestHelper h, EntityPlayerMP p) {
        return DamageSource.causeArrowDamage(new EntityTippedArrow(h.getLevel(), p), p);
    }

    private static List<EntityPig> hurtOnes(List<EntityPig> crowd) {
        List<EntityPig> out = new ArrayList<>();
        for (EntityPig pig : crowd) {
            if (pig.getHealth() < HP) {
                out.add(pig);
            }
        }
        return out;
    }

    // setDead 之后实体要到下一刻才离开世界，同一刻里下一轮的溅射还会把它们当目标；1.20.1 的 discard 是当场移除
    private static void discard(EntityPig pig) {
        pig.world.removeEntityDangerously(pig);
    }

    private static void clear(EntityPig main, List<EntityPig> crowd) {
        discard(main);
        crowd.forEach(SplashLimitTests::discard);
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 200)
    public static void splashTargetLimit(GameTestHelper h) {
        List<EntityPlayerMP> shooters = new ArrayList<>();
        for (int i = 0; i < ROUNDS * 2 + 2; i++) {
            EntityPlayerMP p = KuvaTestKit.player(h);
            p.setHeldItem(EnumHand.MAIN_HAND, splashWeapon());
            // 测试玩家默认站在结构中间，会被溅射算进去
            Vec3d away = h.absoluteVec(new Vec3d(1.5D + i * 2.0D, 2.0D, 40.0D));
            p.setPositionAndUpdate(away.x, away.y, away.z);
            shooters.add(p);
        }
        h.runAfterDelay(2, () -> {
            int shooter = 0;
            long[] unlimited = new long[ROUNDS];
            long[] capped = new long[ROUNDS];
            for (int r = 0; r < ROUNDS; r++) {
                // 不限制：周围每只都挨一下
                KuvaTestKit.override(ModConfig.KUVA_LICH.splashMaxTargets, 0);
                EntityPig main = pig(h, CENTER);
                List<EntityPig> crowd = crowd(h);
                long t0 = System.nanoTime();
                main.attackEntityFrom(arrowFrom(h, shooters.get(shooter++)), HIT);
                unlimited[r] = System.nanoTime() - t0;
                h.assertTrue(main.getHealth() < HP, "主目标应当挨打");
                int hurt = hurtOnes(crowd).size();
                h.assertTrue(hurt == CROWD, "不限制时周围 " + CROWD + " 只都该挨溅射，实际 " + hurt);
                clear(main, crowd);

                KuvaTestKit.override(ModConfig.KUVA_LICH.splashMaxTargets, CAP);
                main = pig(h, CENTER);
                crowd = crowd(h);
                EntityPlayerMP p = shooters.get(shooter++);
                t0 = System.nanoTime();
                main.attackEntityFrom(arrowFrom(h, p), HIT);
                capped[r] = System.nanoTime() - t0;
                List<EntityPig> hit = hurtOnes(crowd);
                h.assertTrue(hit.size() == CAP, "上限 " + CAP + " 时应只打 " + CAP + " 只，实际 " + hit.size());
                EntityPig center = main;
                double far = hit.stream().mapToDouble(e -> e.getDistanceSq(center)).max().orElse(0);
                double nearMissed = crowd.stream().filter(e -> !hit.contains(e))
                        .mapToDouble(e -> e.getDistanceSq(center)).min().orElse(Double.MAX_VALUE);
                h.assertTrue(far <= nearMissed + 1.0E-6, "应当先打近的：打到的最远 " + far + "，没打到的最近 " + nearMissed);

                // 同一刻同一人再打另一只：名额已经用完，周围不再多挨
                if (r == 0) {
                    EntityPig second = pig(h, CENTER.add(new Vec3d(0.0D, 3.0D, 0.0D)));
                    second.attackEntityFrom(arrowFrom(h, p), HIT);
                    h.assertTrue(second.getHealth() < HP, "第二只主目标照常挨打");
                    int after = hurtOnes(crowd).size();
                    h.assertTrue(after == CAP, "同一刻名额用完后不该再溅射，实际挨打的变成 " + after);
                    discard(second);
                }
                clear(main, crowd);
            }

            // 受击无敌：不限制，先打一轮，同一刻换个人用同样的伤害再打另一只，周围血量不变
            KuvaTestKit.override(ModConfig.KUVA_LICH.splashMaxTargets, 0);
            EntityPig main = pig(h, CENTER);
            List<EntityPig> crowd = crowd(h);
            main.attackEntityFrom(arrowFrom(h, shooters.get(shooter++)), HIT);
            float[] before = new float[crowd.size()];
            for (int i = 0; i < crowd.size(); i++) {
                before[i] = crowd.get(i).getHealth();
            }
            EntityPig second = pig(h, CENTER.add(new Vec3d(0.0D, 3.0D, 0.0D)));
            long t0 = System.nanoTime();
            second.attackEntityFrom(arrowFrom(h, shooters.get(shooter)), HIT);
            long invulnerable = System.nanoTime() - t0;
            for (int i = 0; i < crowd.size(); i++) {
                h.assertTrue(crowd.get(i).getHealth() == before[i], "受击无敌里同样的伤害打不进去");
            }
            discard(second);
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
    public static void afterBatch(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }
}
