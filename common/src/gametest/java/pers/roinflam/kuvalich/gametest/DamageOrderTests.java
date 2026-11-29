package pers.roinflam.kuvalich.gametest;

import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.platform.KuvaPlayerData;
import pers.roinflam.kuvalich.init.KuvaLichEnchantments;
import pers.roinflam.kuvalich.module.warframe.WarframeModuleHandler;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.Reference;

/**
 * 同一档里先后不能交换的两组监听，用结果数值钉住：
 * 受伤 LOWEST 武器面板先于先攻（先攻的经验按面板之后的伤害算）；
 * 承伤 LOWEST 战甲抗性先于死亡抵抗（死亡抵抗看的是减免之后还致不致命）。
 * 两组谁先谁后只靠同档的 order，排反了数值会变，这里能看出来。
 */
@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DamageOrderTests {

    private static final String BATCH = "kl_damage_order";
    private static final float PIG_HP = 1000.0F;
    private static final float HIT = 50.0F;

    private DamageOrderTests() {
    }

    private static Pig pig(GameTestHelper h, double x) {
        Pig pig = h.spawn(EntityType.PIG, new Vec3(x, 1, 1.5));
        pig.setNoAi(true);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(PIG_HP);
        pig.setHealth(PIG_HP);
        return pig;
    }

    /** 不暴击、不触发元素、伤害 ×3 的开光剑，面板结果是确定的 */
    private static ItemStack panelSword(boolean firstStrike) {
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        CompoundTag base = new CompoundTag();
        base.putDouble("damage", 3.0D);
        base.putDouble("criticalStrikeProbability", 0.0D);
        base.putDouble("criticalStrikeMultiplier", 1.0D);
        base.putDouble("triggerChance", 0.0D);
        KuvaItemData.update(sword, t -> t.put(Reference.MOD_ID + "_weaponModules", base));
        if (firstStrike) {
            KuvaTestKit.enchant(sword, KuvaLichEnchantments.FIRST_STRIKE, 1);
        }
        return sword;
    }

    private static void fallModule(ServerPlayer p) {
        ItemStack stack = new ItemStack(Items.PAPER);
        KuvaItemData.updateSub(stack, "kuvalich_modules", mt -> {
            mt.putInt("ModuleLevel", 10);
            ListTag list = new ListTag();
            CompoundTag a = new CompoundTag();
            a.putString("attributeType", "fallProtection");
            a.putDouble("attributeValue", 0.5D);
            list.add(a);
            mt.put("attributeList", list);
        });
        KuvaTestKit.ifPresent(KuvaPlayerData.get().modules(p), m -> m.setOne(stack));
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void firstStrikeAfterWeaponPanel(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        h.runAfterDelay(2, () -> {
            Pig control = pig(h, 1.5);
            Pig target = pig(h, 3.5);

            p.setItemInHand(InteractionHand.MAIN_HAND, panelSword(false));
            h.assertTrue(control.hurt(p.damageSources().playerAttack(p), HIT), "对照那只应当打得进去");
            float panel = (PIG_HP - control.getHealth()) / HIT;
            h.assertTrue(panel >= 2.0F, "面板倍率应当明显大于 1 才分得出先后，实际 " + panel);

            p.setItemInHand(InteractionHand.MAIN_HAND, panelSword(true));
            int xp0 = p.totalExperience;
            h.assertTrue(target.hurt(p.damageSources().playerAttack(p), HIT), "这一下应当打得进去");
            float took = PIG_HP - target.getHealth();
            float afterPanel = HIT * panel;
            h.assertTrue(Math.abs(took - afterPanel * 2.0F) < 0.01F,
                    "先攻 I 应当把面板后的伤害翻倍：应为 " + afterPanel * 2.0F + "，实际 " + took);
            // 先攻的经验 = 额外伤害 × 0.1，额外伤害按它看到的伤害算；排在面板前面时只有面板前的 1/3
            int expected = (int) Math.min(1000, Math.min(PIG_HP * 0.33F, afterPanel * 0.1F));
            int gained = p.totalExperience - xp0;
            h.assertTrue(gained == expected,
                    "先攻给的经验应按面板之后的伤害算：应为 " + expected + "，实际 " + gained);
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 120)
    public static void deathResistanceAfterWarframeProtection(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        fallModule(p);
        ItemStack boots = new ItemStack(Items.LEATHER_BOOTS);
        KuvaTestKit.enchant(boots, KuvaLichEnchantments.DEATH_RESISTANCE, 3);
        p.setItemSlot(EquipmentSlot.FEET, boots);
        p.giveExperiencePoints(5000);
        // 新进服的玩家前 60 tick 不吃伤害
        h.runAfterDelay(65, () -> {
            double m = WarframeModuleHandler.getCachedAttributes(p).getOrDefault("fallProtection", 1.0D);
            h.assertTrue(m > 0.05D && m < 0.9D, "摔落减免倍率应在 (0.05, 0.9) 之间，实际 " + m);
            float hp = 10.0F;

            // 减免之后还是致命：死亡抵抗接手，剩 1 血、扣经验
            p.setHealth(hp);
            p.invulnerableTime = 0;
            int xp0 = p.totalExperience;
            p.hurt(p.damageSources().fall(), (float) (hp / m * 1.5D));
            h.assertTrue(Math.abs(p.getHealth() - 1.0F) < 0.01F,
                    "减免后仍致命时死亡抵抗应当留 1 血，实际 " + p.getHealth());
            h.assertTrue(p.totalExperience < xp0, "死亡抵抗应当扣经验");

            // 原始伤害致命、减免之后不致命：死亡抵抗不该出手
            p.setHealth(hp);
            p.invulnerableTime = 0;
            int xp1 = p.totalExperience;
            float raw = (float) ((hp + hp / m) / 2.0D);
            p.hurt(p.damageSources().fall(), raw);
            float expected = hp - (float) (raw * m);
            h.assertTrue(Math.abs(p.getHealth() - expected) < 0.01F,
                    "减免后不致命时只按减免扣血：应剩 " + expected + "，实际 " + p.getHealth());
            h.assertTrue(p.totalExperience == xp1,
                    "减免后不致命时不该扣经验：之前 " + xp1 + "，之后 " + p.totalExperience);
            h.succeed();
        });
    }

    @AfterBatch(batch = BATCH)
    public static void afterBatch(ServerLevel level) {
        KuvaTestKit.afterBatch(level);
    }
}
