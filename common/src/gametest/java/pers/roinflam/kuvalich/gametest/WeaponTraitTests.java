package pers.roinflam.kuvalich.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.horse.Donkey;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.bus.event.LivingDamageEvent;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.dynamicattribute.DynamicAttributeManager;
import pers.roinflam.kuvalich.dynamicattribute.DynamicAttribute;
import pers.roinflam.kuvalich.dynamicattribute.DynamicAttributes;
import pers.roinflam.kuvalich.entity.KuvaMasterEntity;
import pers.roinflam.kuvalich.init.KuvaLichEntities;
import pers.roinflam.kuvalich.item.weapon.SanctiMagistar;
import pers.roinflam.kuvalich.item.weapon.DestrezaPrime;
import pers.roinflam.kuvalich.item.weapon.WeaponTrait;
import pers.roinflam.kuvalich.module.weapon.WeaponCombatHandler;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;
import pers.roinflam.kuvalich.utils.Reference;

import java.lang.reflect.Field;
import java.util.Locale;
import java.util.Map;

@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WeaponTraitTests {
    private static final String BATCH = "kl_weapon_traits";

    private static void equip(ServerPlayer player, WeaponTrait trait) {
        String path = trait.name().toLowerCase(Locale.ROOT);
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(KuvaIds.of(Reference.MOD_ID, path)));
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.setOnGround(false);
    }

    private static Zombie dummy(GameTestHelper h, Vec3 at) {
        Zombie z = EntityType.ZOMBIE.create(h.getLevel());
        z.moveTo(at.x, at.y, at.z, 0, 0);
        z.setNoAi(true);
        z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        z.setHealth(1000);
        h.getLevel().addFreshEntity(z);
        return z;
    }

    private static void charged(ServerPlayer player, LivingEntity target) {
        try {
            Field field = LivingEntity.class.getDeclaredField("attackStrengthTicker");
            field.setAccessible(true);
            field.setInt(player, 200);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
        target.invulnerableTime = 0;
        player.attack(target);
    }

    // 固定结算前的数值，排除武器词条、暴击与护甲对倍率断言的影响。
    private static float hit(ServerPlayer player, LivingEntity target, float strength) {
        var event = new LivingDamageEvent.Pre(target, player.damageSources().playerAttack(player), 20);
        WeaponTrait.of(player.getMainHandItem().getItem()).onHit(event, player, strength);
        return event.getAmount();
    }

    private static void release(ServerPlayer player, int ticks) {
        ItemStack stack = player.getMainHandItem();
        stack.use(player.level(), player, InteractionHand.MAIN_HAND);
        stack.releaseUsing(player.level(), player, stack.getUseDuration(player) - ticks);
        player.stopUsingItem();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void facingAndDistanceChangeTheBonus(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        Zombie z = dummy(h, p.position().add(0, 0, 1.5));
        equip(p, WeaponTrait.DESTREZA_PRIME);
        h.assertTrue(hit(p, z, .65F) == 20 && hit(p, z, .66F) == 35, "技巧之剑的冷却门槛或背刺倍率错误");
        z.setYRot(180);
        h.assertTrue(hit(p, z, 1) == 25, "正面命中不应触发背刺");
        equip(p, WeaponTrait.PRISMA_VERITUX);
        h.assertTrue(hit(p, z, 1) == 20, "巨剑贴身无距离加成");
        z.moveTo(p.getX(), p.getY(), p.getZ() + 3);
        h.assertTrue(hit(p, z, 1) == 25, "巨剑远端增伤错误");
        z.moveTo(p.getX(), p.getY(), p.getZ() + 5.5);
        h.assertTrue(hit(p, z, 1) == 35, "巨剑远端增伤应封顶");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void cleaveCountsOnlyFrontalHits(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        equip(p, WeaponTrait.GRAM_PRIME);
        Zombie main = dummy(h, p.position().add(0, 0, 1.5));
        Zombie side = dummy(h, p.position().add(1.2, 0, 1.5));
        Zombie behind = dummy(h, p.position().add(0, 0, -1.5));
        h.assertTrue(hit(p, main, .8F) == 20 && side.getHealth() == 1000, "冷却未满不应连带伤害");
        h.assertTrue(hit(p, main, 1) == 22 && side.getHealth() < 1000, "格拉姆应按实际扫中的目标增伤");
        h.assertTrue(behind.getHealth() == 1000 && main.getHealth() == 1000, "不应回扫背后或重复击中主目标");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void purgeAndWoundedThreshold(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        Zombie z = dummy(h, p.position().add(0, 0, 1.5));
        equip(p, WeaponTrait.PARACESIS);
        z.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 80, 0));
        h.assertTrue(hit(p, z, 1) == 30 && !z.hasEffect(MobEffects.DAMAGE_RESISTANCE), "心智之殁应移除抗性");
        h.assertTrue(hit(p, z, 1) == 20, "同一效果只能驱散一次");
        equip(p, WeaponTrait.MACHETE);
        z.setHealth(501);
        h.assertTrue(hit(p, z, 1) == 20, "高于半血不应重创");
        z.setHealth(500);
        h.assertTrue(hit(p, z, 1) == 30, "半血时应触发砍刀增伤");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void sanctiSharesHealingWithOwnedPets(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        equip(p, WeaponTrait.SANCTI_MAGISTAR);
        p.setHealth(4);
        Zombie z = dummy(h, p.position().add(0, 0, 1.5));
        Wolf pet = EntityType.WOLF.create(h.getLevel());
        Wolf wild = EntityType.WOLF.create(h.getLevel());
        pet.tame(p);
        for (Wolf wolf : new Wolf[]{pet, wild}) {
            wolf.moveTo(p.getX() + (wolf == pet ? 1 : -1), p.getY(), p.getZ());
            wolf.setHealth(2);
            h.getLevel().addFreshEntity(wolf);
        }
        hit(p, z, 1);
        h.assertTrue(p.getHealth() == 6 && pet.getHealth() == 4 && wild.getHealth() == 2, "圣洁执法者治疗范围或归属错误");
        var fall = new LivingDamageEvent.Pre(p, p.damageSources().fall(), 10);
        SanctiMagistar.onLivingDamage(fall);
        h.assertTrue(fall.getAmount() == 5, "手持时应减免环境伤害");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void reaperUsesEffectiveDamageWithoutCharge(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        equip(p, WeaponTrait.REAPER_PRIME);
        Zombie z = dummy(h, p.position().add(0, 0, 1.5));
        p.setHealth(2);
        hit(p, z, 1);
        h.assertTrue(p.getHealth() == 4, "收割者常规吸血量错误");
        z.setHealth(500);
        hit(p, z, 1);
        h.assertTrue(p.getHealth() == 7, "半血吸血应受单次回复上限约束");
        z.setHealth(1);
        hit(p, z, 1);
        h.assertTrue(Math.abs(p.getHealth() - 7.2F) < .001, "不能按溢出伤害吸血");
        p.setDeltaMovement(Vec3.ZERO);
        ItemStack scythe = p.getMainHandItem();
        h.assertTrue(!scythe.use(p.level(), p, InteractionHand.MAIN_HAND).getResult().consumesAction()
                && !p.isUsingItem(), "收割者不应占用右键或抢占副手");
        release(p, 20);
        h.assertTrue(p.getDeltaMovement().lengthSqr() == 0 && !p.getCooldowns().isOnCooldown(scythe.getItem()),
                "收割者不再冲刺");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void pennantNeedsFullChargeAndRewardsKills(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        equip(p, WeaponTrait.PENNANT);
        p.setDeltaMovement(Vec3.ZERO);
        Zombie z = dummy(h, p.position().add(0, 0, 1.5));
        z.setHealth(.1F);
        release(p, 19);
        h.assertTrue(z.isAlive() && !p.getCooldowns().isOnCooldown(p.getMainHandItem().getItem()),
                "尖幡未蓄满不应消耗冷却或造成伤害");
        release(p, 20);
        h.assertTrue(!z.isAlive() && p.getDeltaMovement().lengthSqr() == 0 && p.getCooldowns().isOnCooldown(p.getMainHandItem().getItem()),
                "尖幡回旋未击杀、发生位移或未进入冷却");
        var haste = p.getEffect(MobEffects.DIG_SPEED);
        h.assertTrue(haste != null && haste.getAmplifier() == 4, "回旋击杀应获得急迫");
        h.succeed();
    }

    private static Object slash(LivingEntity target) {
        try {
            Field states = WeaponCombatHandler.ElementDotRegistry.class.getDeclaredField("STATES");
            states.setAccessible(true);
            Object dots = ((Map<?, ?>) states.get(null)).get(target.getUUID());
            return dots instanceof Map<?, ?> entries ? entries.get("slash") : null;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void pennantHitsVisibleTargetsOnceAllAround(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        equip(p, WeaponTrait.PENNANT);
        Zombie behind = dummy(h, p.position().add(0, 0, -2));
        Zombie side = dummy(h, p.position().add(-2, 0, 0));
        Zombie screened = dummy(h, p.position().add(2.8, 0, 0));
        Zombie far = dummy(h, p.position().add(0, 0, 4.35));
        BlockPos wall = BlockPos.containing(p.getEyePosition().add(1.35, 0, 0));
        var state = p.level().getBlockState(wall);
        try {
            p.level().setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
            release(p, 19);
            h.assertTrue(behind.getHealth() == 1000 && slash(behind) == null, "未蓄满触发了切割");
            release(p, 20);
            Object bleed = slash(behind);
            h.assertTrue(behind.getHealth() < 1000 && side.getHealth() < 1000
                    && bleed != null && slash(side) != null, "背后和侧面的敌人都要触发切割");
            h.assertTrue(screened.getHealth() == 1000 && slash(screened) == null
                    && far.getHealth() == 1000 && slash(far) == null, "不能隔墙或超出四格");
            float health = behind.getHealth();
            behind.invulnerableTime = 0;
            release(p, 20);
            h.assertTrue(behind.getHealth() == health, "冷却期间不能重复结算");
            p.getCooldowns().removeCooldown(p.getMainHandItem().getItem());
            release(p, 20);
            h.assertTrue(behind.getHealth() < health && slash(behind) == bleed, "重复切割只能刷新同一条持续伤害");
        } finally {
            p.level().setBlockAndUpdate(wall, state);
            WeaponCombatHandler.ElementDotRegistry.clear(behind);
            WeaponCombatHandler.ElementDotRegistry.clear(side);
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void chargedThrustHitsALineAndSkipsTheFlank(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        // 1.21 的测试场地四周有屏障，站在 5 格场地正中时 3.65 格外的目标在屏障后面，先退到北沿。
        p.teleportTo(h.getLevel(), p.getX(), p.getY(), h.absoluteVec(new Vec3(0, 0, .5)).z, 0, 0);
        equip(p, WeaponTrait.DESTREZA_PRIME);
        Zombie near = dummy(h, p.position().add(0, 0, 1.55));
        Zombie far = dummy(h, p.position().add(0, 0, 3.65));
        Zombie flank = dummy(h, p.position().add(1.4, 0, 2));
        release(p, DestrezaPrime.WINDUP - 1);
        h.assertTrue(near.getHealth() == 1000, "刺剑蓄力提前结算");
        release(p, DestrezaPrime.WINDUP);
        h.assertTrue(near.getHealth() < far.getHealth() && far.getHealth() < 1000 && flank.getHealth() == 1000,
                "刺剑首目标高伤、直线贯穿、侧方落空");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void hammersHaveSeparateChargeEffects(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        Zombie z = dummy(h, p.position().add(0, 0, 1.5));
        equip(p, WeaponTrait.KUVA_SHILDEG);
        release(p, 17);
        h.assertTrue(z.getHealth() == 1000, "希尔德蓄力提前结算");
        release(p, 18);
        h.assertTrue(DynamicAttributeManager.has(z, DynamicAttributes.PUNCTURE), "希尔德未施加穿刺");
        equip(p, WeaponTrait.ARCA_TITRON);
        DynamicAttributeManager.apply(p, DynamicAttributes.ARCA_TITRON.createInstance(400, 2));
        z.invulnerableTime = 0;
        release(p, 15);
        h.assertTrue(DynamicAttributeManager.has(p, DynamicAttributes.ARCA_TITRON), "提前松手不能消耗储能");
        release(p, 16);
        h.assertTrue(!DynamicAttributeManager.has(p, DynamicAttributes.ARCA_TITRON)
                && DynamicAttributeManager.has(z, DynamicAttributes.ELECTRICITY_PARALYSIS), "弧电锤未放电");
        equip(p, WeaponTrait.SANCTI_MAGISTAR);
        p.setHealth(6);
        z.invulnerableTime = 0;
        release(p, 19);
        h.assertTrue(p.getHealth() == 6, "未蓄满不能治疗");
        release(p, 20);
        h.assertTrue(p.getHealth() > 6 && p.getHealth() <= 10, "重锤命中后应按损血治疗");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void traitsMatchItems(GameTestHelper h) {
        ServerPlayer player = KuvaTestKit.player(h);
        for (WeaponTrait trait : WeaponTrait.values()) {
            equip(player, trait);
            h.assertTrue(WeaponTrait.byId(trait.id) == trait && WeaponTrait.of(player.getMainHandItem().getItem()) == trait,
                    "武器注册名或命中编号错误 " + trait);
        }
        h.assertTrue(WeaponTrait.byId(0) == null && WeaponTrait.byId(255) == null, "未知编号应忽略");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void shildegRequiresMainSwing(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        equip(p, WeaponTrait.KUVA_SHILDEG);
        Zombie z = dummy(h, p.position().add(0, 0, 1.5));
        p.resetAttackStrengthTicker();
        p.attack(z);
        h.assertTrue(!DynamicAttributeManager.has(z, DynamicAttributes.PUNCTURE), "冷却未满不应穿刺");
        charged(p, z);
        h.assertTrue(DynamicAttributeManager.has(z, DynamicAttributes.PUNCTURE), "主击应读到重置前的冷却");
        DynamicAttributeManager.remove(z, DynamicAttributes.PUNCTURE);
        z.invulnerableTime = 0;
        z.hurt(p.damageSources().playerAttack(p), 3);
        h.assertTrue(!DynamicAttributeManager.has(z, DynamicAttributes.PUNCTURE), "挥击结束后不应串给其它伤害");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void vitricaShattersOnce(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        equip(p, WeaponTrait.VITRICA);
        Zombie z = dummy(h, p.position().add(0, 0, 1.5));
        Zombie other = dummy(h, z.position().add(1, 0, 0));
        Cow cow = EntityType.COW.create(h.getLevel());
        cow.moveTo(z.getX() - 1, z.getY(), z.getZ(), 0, 0);
        h.getLevel().addFreshEntity(cow);
        float cowHealth = cow.getHealth();
        charged(p, z);
        h.assertTrue(DynamicAttributeManager.getAmplifier(z, DynamicAttributes.VITRICA) == 3
                && remaining(z, DynamicAttributes.VITRICA) == 140, "首击应施加 7 秒玻璃化");
        float before = other.getHealth();
        charged(p, z);
        h.assertTrue(!DynamicAttributeManager.has(z, DynamicAttributes.VITRICA), "次击应消耗玻璃化");
        h.assertTrue(other.getHealth() < before && !DynamicAttributeManager.has(other, DynamicAttributes.VITRICA),
                "碎裂附伤不能递归施加玻璃化");
        h.assertTrue(cow.getHealth() == cowHealth, "附伤不能打到中立生物");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void chargeAndDischarge(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        equip(p, WeaponTrait.ARCA_TITRON);
        Vec3 at = p.position().add(0, 0, 1.5);
        for (int i = 0; i < 6; i++) {
            Zombie enemy = dummy(h, at);
            enemy.setHealth(0.1F);
            charged(p, enemy);
            h.assertTrue(DynamicAttributeManager.getAmplifier(p, DynamicAttributes.ARCA_TITRON) == Math.min(i, 4),
                    "弧电充能未按主目标击杀叠至五层");
        }
        Zombie target = dummy(h, at);
        p.setShiftKeyDown(true);
        charged(p, target);
        h.assertTrue(!DynamicAttributeManager.has(p, DynamicAttributes.ARCA_TITRON), "潜行重击应耗尽充能");
        h.assertTrue(DynamicAttributeManager.has(target, DynamicAttributes.ELECTRICITY_PARALYSIS), "放电应麻痹主目标");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void comboAndCorrosion(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        Zombie target = dummy(h, p.position().add(0, 0, 1.5));
        equip(p, WeaponTrait.GUANDAO_PRIME);
        for (int i = 1; i <= 6; i++) {
            charged(p, target);
            int speed = DynamicAttributeManager.getAmplifier(p, DynamicAttributes.GUANDAO_PRIME) + 1;
            h.assertTrue(speed == Math.min(i * 8, 40), "关刀攻速叠层错误 " + speed);
        }
        equip(p, WeaponTrait.CAUSTACYST);
        charged(p, target);
        h.assertTrue(DynamicAttributeManager.getAmplifier(target, DynamicAttributes.CORROSION) == 3,
                "非毒素灼蚀变体镰应施加四层腐蚀");
        KuvaWeaponUtil.setType(p.getMainHandItem(), "poison");
        charged(p, target);
        h.assertTrue(DynamicAttributeManager.getAmplifier(target, DynamicAttributes.CORROSION) == 6,
                "毒素型灼蚀变体镰应施加七层腐蚀");
        h.succeed();
    }

    private static int remaining(LivingEntity entity, DynamicAttribute attribute) {
        return DynamicAttributeManager.getInstances(entity).stream().filter(i -> i.getAttribute() == attribute)
                .mapToInt(i -> i.getDuration()).findFirst().orElse(0);
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void arcaChargesFromAnyKillButNotFromItsOwnBlasts(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        equip(p, WeaponTrait.ARCA_TITRON);
        Vec3 at = p.position().add(0, 0, 1.5);
        dummy(h, at).hurt(p.damageSources().playerAttack(p), 5000);
        h.assertTrue(DynamicAttributeManager.getAmplifier(p, DynamicAttributes.ARCA_TITRON) == 0,
                "挥击以外的击杀也应充能");
        h.assertTrue(remaining(p, DynamicAttributes.ARCA_TITRON) > 72000, "充能不应按时间流失");
        Zombie weak = dummy(h, at);
        weak.setHealth(.1F);
        p.setShiftKeyDown(true);
        charged(p, weak);
        p.setShiftKeyDown(false);
        h.assertTrue(!weak.isAlive() && !DynamicAttributeManager.has(p, DynamicAttributes.ARCA_TITRON),
                "放电打死主目标不应返还充能");
        DynamicAttributeManager.apply(p, DynamicAttributes.ARCA_TITRON.createInstance(400, 0));
        Zombie fragile = dummy(h, at);
        fragile.setHealth(.1F);
        release(p, 16);
        h.assertTrue(!fragile.isAlive() && !DynamicAttributeManager.has(p, DynamicAttributes.ARCA_TITRON),
                "蓄力重击打死的敌人不应返还充能");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void pennantRewardsOnlySpinKills(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        equip(p, WeaponTrait.PENNANT);
        Zombie first = dummy(h, p.position().add(0, 0, 1.5));
        first.setHealth(.1F);
        charged(p, first);
        h.assertTrue(!first.isAlive() && !p.hasEffect(MobEffects.DIG_SPEED), "普通挥击击杀不应获得急迫");
        for (int i = 0; i < 2; i++) dummy(h, p.position().add(i == 0 ? 1.5 : -1.5, 0, 0)).setHealth(.1F);
        release(p, 20);
        var haste = p.getEffect(MobEffects.DIG_SPEED);
        h.assertTrue(haste != null && haste.getAmplifier() == 4 && haste.getDuration() == 200,
                "回旋击杀两名敌人应获得 10 秒急迫 V");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void macheteLeavesCarriedItemsAlone(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        equip(p, WeaponTrait.MACHETE);
        Zombie z = dummy(h, p.position().add(0, 0, 1.5));
        z.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND, 10));
        z.setGuaranteedDrop(EquipmentSlot.MAINHAND);
        z.hurt(p.damageSources().playerAttack(p), 5000);
        int diamonds = 0;
        for (ItemEntity drop : h.getLevel().getEntitiesOfClass(ItemEntity.class, z.getBoundingBox().inflate(3))) {
            if (drop.getItem().is(Items.DIAMOND)) diamonds += drop.getItem().getCount();
            h.assertTrue(drop.getItem().getCount() <= drop.getItem().getMaxStackSize(), "掉落不能超出堆叠上限");
            drop.discard();
        }
        h.assertTrue(!z.isAlive() && diamonds == 10, "生物捡来的物品不能跟着翻倍，实际 " + diamonds);
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void macheteSkipsSaddleChestAndCarriedBlock(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        equip(p, WeaponTrait.MACHETE);
        Pig pig = EntityType.PIG.create(h.getLevel());
        pig.equipSaddle(new ItemStack(Items.SADDLE), null);
        Donkey donkey = EntityType.DONKEY.create(h.getLevel());
        donkey.setChest(true);
        EnderMan enderman = EntityType.ENDERMAN.create(h.getLevel());
        enderman.setCarriedBlock(Blocks.DIRT.defaultBlockState());
        Mob[] mobs = {pig, donkey, enderman};
        Vec3 at = p.position().add(0, 0, 1.5);
        for (Mob mob : mobs) {
            mob.moveTo(at.x, at.y, at.z, 0, 0);
            mob.setNoAi(true);
            h.getLevel().addFreshEntity(mob);
            mob.hurt(p.damageSources().playerAttack(p), 5000);
        }
        int saddles = 0, chests = 0, dirt = 0;
        for (ItemEntity drop : h.getLevel().getEntitiesOfClass(ItemEntity.class, pig.getBoundingBox().inflate(4))) {
            ItemStack stack = drop.getItem();
            if (stack.is(Items.SADDLE)) saddles += stack.getCount();
            if (stack.is(Items.CHEST)) chests += stack.getCount();
            if (stack.is(Items.DIRT)) dirt += stack.getCount();
            drop.discard();
        }
        h.assertTrue(saddles == 1 && chests == 1 && dirt == 1,
                "鞍、驮箱、末影人搬的方块不能翻倍，实际 " + saddles + " / " + chests + " / " + dirt);
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void paracesisResetsLichAdaptation(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        KuvaMasterEntity lich = KuvaLichEntities.KUVA_MASTER.get().create(h.getLevel());
        lich.setPos(p.position().add(0, 0, 2));
        lich.setNoAi(true);
        h.getLevel().addFreshEntity(lich);
        try {
            for (int i = 0; i < 3; i++) lich.applyResistance(p.damageSources().playerAttack(p), 10);
            h.assertTrue(lich.getAdaptPacked() != 0, "测试前提：玄骸应已适应近战");
            equip(p, WeaponTrait.PARACESIS);
            h.assertTrue(hit(p, lich, .5F) == 20 && lich.getAdaptPacked() != 0, "冷却未满不应清除适应");
            h.assertTrue(hit(p, lich, 1) == 30 && lich.getAdaptPacked() == 0, "心智之殁应清除玄骸的适应层数");
        } finally {
            lich.discard();
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "kl_cfg_trait_limit")
    public static void secondarySharesBudget(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        KuvaTestKit.override(ModConfig.KUVA_LICH.splashMaxTargets, 1);
        Zombie a = dummy(h, p.position().add(0, 0, 1.5));
        Zombie b = dummy(h, p.position().add(1, 0, 1.5));
        h.assertTrue(!WeaponCombatHandler.secondaryHit(p, a, Float.NaN), "非有限伤害不应占名额");
        h.assertTrue(WeaponCombatHandler.secondaryHit(p, a, 10), "首次附伤应生效");
        h.assertTrue(!WeaponCombatHandler.secondaryHit(p, b, 10), "同刻不能超出名额");
        h.assertTrue(!WeaponCombatHandler.isApplyingSplash() && WeaponCombatHandler.splashMainTarget() == null,
                "附伤结束未复位");
        h.succeed();
    }

    @AfterBatch(batch = BATCH)
    public static void afterBatch(ServerLevel level) {
        KuvaTestKit.afterBatch(level);
    }

    @AfterBatch(batch = "kl_cfg_trait_limit")
    public static void resetBudget(ServerLevel level) {
        KuvaTestKit.afterBatch(level);
    }
}
