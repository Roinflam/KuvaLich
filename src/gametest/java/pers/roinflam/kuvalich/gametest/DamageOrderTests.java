package pers.roinflam.kuvalich.gametest;

import net.minecraft.util.DamageSource;
import pers.roinflam.kuvalich.mc112test.AfterBatch;
import pers.roinflam.kuvalich.mc112test.GameTest;
import pers.roinflam.kuvalich.mc112test.GameTestHelper;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.WorldServer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumHand;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Items;
import net.minecraft.util.math.Vec3d;
import pers.roinflam.kuvalich.mc112test.GameTestHolder;
import pers.roinflam.kuvalich.mc112test.PrefixGameTestTemplate;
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

    private static EntityPig pig(GameTestHelper h, double x) {
        EntityPig pig = h.spawn(EntityPig.class, new Vec3d(x, 1, 1.5));
        pig.setNoAI(true);
        pig.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(PIG_HP);
        pig.setHealth(PIG_HP);
        return pig;
    }

    /** 不暴击、不触发元素、伤害 ×3 的开光剑，面板结果是确定的 */
    private static ItemStack panelSword(boolean firstStrike) {
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        NBTTagCompound base = new NBTTagCompound();
        base.setDouble("damage", 3.0D);
        base.setDouble("criticalStrikeProbability", 0.0D);
        base.setDouble("criticalStrikeMultiplier", 1.0D);
        base.setDouble("triggerChance", 0.0D);
        KuvaItemData.update(sword, t -> t.setTag(Reference.MOD_ID + "_weaponModules", base));
        if (firstStrike) {
            sword.addEnchantment(KuvaLichEnchantments.FIRST_STRIKE.get(), 1);
        }
        return sword;
    }

    private static void fallModule(EntityPlayerMP p) {
        ItemStack stack = new ItemStack(Items.PAPER);
        KuvaItemData.updateSub(stack, "kuvalich_modules", mt -> {
            mt.setInteger("ModuleLevel", 10);
            NBTTagList list = new NBTTagList();
            NBTTagCompound a = new NBTTagCompound();
            a.setString("attributeType", "fallProtection");
            a.setDouble("attributeValue", 0.5D);
            list.appendTag(a);
            mt.setTag("attributeList", list);
        });
        KuvaTestKit.ifPresent(KuvaPlayerData.get().modules(p), m -> m.setOne(stack));
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void firstStrikeAfterWeaponPanel(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        h.runAfterDelay(2, () -> {
            EntityPig control = pig(h, 1.5);
            EntityPig target = pig(h, 3.5);

            p.setHeldItem(EnumHand.MAIN_HAND, panelSword(false));
            h.assertTrue(control.attackEntityFrom(DamageSource.causePlayerDamage(p), HIT), "对照那只应当打得进去");
            float panel = (PIG_HP - control.getHealth()) / HIT;
            h.assertTrue(panel >= 2.0F, "面板倍率应当明显大于 1 才分得出先后，实际 " + panel);

            p.setHeldItem(EnumHand.MAIN_HAND, panelSword(true));
            int xp0 = p.experienceTotal;
            h.assertTrue(target.attackEntityFrom(DamageSource.causePlayerDamage(p), HIT), "这一下应当打得进去");
            float took = PIG_HP - target.getHealth();
            float afterPanel = HIT * panel;
            h.assertTrue(Math.abs(took - afterPanel * 2.0F) < 0.01F,
                    "先攻 I 应当把面板后的伤害翻倍：应为 " + afterPanel * 2.0F + "，实际 " + took);
            // 先攻的经验 = 额外伤害 × 0.1，额外伤害按它看到的伤害算；排在面板前面时只有面板前的 1/3
            int expected = (int) Math.min(1000, Math.min(PIG_HP * 0.33F, afterPanel * 0.1F));
            int gained = p.experienceTotal - xp0;
            h.assertTrue(gained == expected,
                    "先攻给的经验应按面板之后的伤害算：应为 " + expected + "，实际 " + gained);
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 120)
    public static void deathResistanceAfterWarframeProtection(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        fallModule(p);
        ItemStack boots = new ItemStack(Items.LEATHER_BOOTS);
        boots.addEnchantment(KuvaLichEnchantments.DEATH_RESISTANCE.get(), 3);
        p.setItemStackToSlot(EntityEquipmentSlot.FEET, boots);
        p.addExperience(5000);
        // 新进服的玩家前 60 tick 不吃伤害
        h.runAfterDelay(65, () -> {
            double m = WarframeModuleHandler.getCachedAttributes(p).getOrDefault("fallProtection", 1.0D);
            h.assertTrue(m > 0.05D && m < 0.9D, "摔落减免倍率应在 (0.05, 0.9) 之间，实际 " + m);
            float hp = 10.0F;

            // 减免之后还是致命：死亡抵抗接手，剩 1 血、扣经验
            p.setHealth(hp);
            p.hurtResistantTime = 0;
            int xp0 = p.experienceTotal;
            p.attackEntityFrom(DamageSource.FALL, (float) (hp / m * 1.5D));
            h.assertTrue(Math.abs(p.getHealth() - 1.0F) < 0.01F,
                    "减免后仍致命时死亡抵抗应当留 1 血，实际 " + p.getHealth());
            h.assertTrue(p.experienceTotal < xp0, "死亡抵抗应当扣经验");

            // 原始伤害致命、减免之后不致命：死亡抵抗不该出手
            p.setHealth(hp);
            p.hurtResistantTime = 0;
            int xp1 = p.experienceTotal;
            float raw = (float) ((hp + hp / m) / 2.0D);
            p.attackEntityFrom(DamageSource.FALL, raw);
            float expected = hp - (float) (raw * m);
            h.assertTrue(Math.abs(p.getHealth() - expected) < 0.01F,
                    "减免后不致命时只按减免扣血：应剩 " + expected + "，实际 " + p.getHealth());
            h.assertTrue(p.experienceTotal == xp1,
                    "减免后不致命时不该扣经验：之前 " + xp1 + "，之后 " + p.experienceTotal);
            h.succeed();
        });
    }

    @AfterBatch(batch = BATCH)
    public static void afterBatch(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }
}
