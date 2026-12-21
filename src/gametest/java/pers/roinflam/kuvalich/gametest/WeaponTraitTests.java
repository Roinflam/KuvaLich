package pers.roinflam.kuvalich.gametest;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityDonkey;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.CooldownTracker;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraft.block.state.IBlockState;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import pers.roinflam.kuvalich.bus.event.LivingDamageEvent;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.dynamicattribute.DynamicAttribute;
import pers.roinflam.kuvalich.dynamicattribute.DynamicAttributeManager;
import pers.roinflam.kuvalich.dynamicattribute.DynamicAttributes;
import pers.roinflam.kuvalich.entity.KuvaMasterEntity;
import pers.roinflam.kuvalich.init.KuvaLichEntities;
import pers.roinflam.kuvalich.item.weapon.DestrezaPrime;
import pers.roinflam.kuvalich.item.weapon.SanctiMagistar;
import pers.roinflam.kuvalich.item.weapon.WeaponTrait;
import pers.roinflam.kuvalich.mc112test.AfterBatch;
import pers.roinflam.kuvalich.mc112test.GameTest;
import pers.roinflam.kuvalich.mc112test.GameTestHelper;
import pers.roinflam.kuvalich.mc112test.GameTestHolder;
import pers.roinflam.kuvalich.mc112test.MockPlayers;
import pers.roinflam.kuvalich.mc112test.PrefixGameTestTemplate;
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

    private static void equip(EntityPlayerMP player, WeaponTrait trait) {
        String path = trait.name().toLowerCase(Locale.ROOT);
        ItemStack stack = new ItemStack(ForgeRegistries.ITEMS.getValue(KuvaIds.of(Reference.MOD_ID, path)));
        player.setHeldItem(EnumHand.MAIN_HAND, stack);
        player.onGround = false;
    }

    private static EntityZombie dummy(GameTestHelper h, Vec3d at) {
        EntityZombie z = new EntityZombie(h.getLevel());
        z.setLocationAndAngles(at.x, at.y, at.z, 0, 0);
        z.setNoAI(true);
        z.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(1000);
        z.setHealth(1000);
        h.getLevel().spawnEntity(z);
        return z;
    }

    private static void charged(EntityPlayerMP player, EntityLivingBase target) {
        MockPlayers.readySwing(player);
        target.hurtResistantTime = 0;
        player.attackTargetEntityWithCurrentItem(target);
    }

    // 固定结算前的数值，排除武器词条、暴击与护甲对倍率断言的影响。
    private static float hit(EntityPlayerMP player, EntityLivingBase target, float strength) {
        LivingDamageEvent.Pre event = new LivingDamageEvent.Pre(target, DamageSource.causePlayerDamage(player), 20);
        WeaponTrait.of(player.getHeldItemMainhand().getItem()).onHit(event, player, strength);
        return event.getAmount();
    }

    private static void release(EntityPlayerMP player, int ticks) {
        ItemStack stack = player.getHeldItemMainhand();
        stack.useItemRightClick(player.world, player, EnumHand.MAIN_HAND);
        stack.onPlayerStoppedUsing(player.world, player, stack.getMaxItemUseDuration() - ticks);
        player.resetActiveHand();
    }

    // 1.12.2 的 CooldownTracker.removeCooldown 不是公开方法，直接清它的冷却表
    private static void clearCooldown(EntityPlayerMP player, Item item) {
        try {
            for (Field f : CooldownTracker.class.getDeclaredFields()) {
                if (Map.class.isAssignableFrom(f.getType())) {
                    f.setAccessible(true);
                    ((Map<?, ?>) f.get(player.getCooldownTracker())).remove(item);
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void still(EntityPlayerMP player) {
        player.motionX = 0;
        player.motionY = 0;
        player.motionZ = 0;
    }

    private static boolean still0(EntityPlayerMP player) {
        return player.motionX == 0 && player.motionY == 0 && player.motionZ == 0;
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void facingAndDistanceChangeTheBonus(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        EntityZombie z = dummy(h, p.getPositionVector().add(new Vec3d(0, 0, 1.5)));
        equip(p, WeaponTrait.DESTREZA_PRIME);
        h.assertTrue(hit(p, z, .65F) == 20 && hit(p, z, .66F) == 35, "技巧之剑的冷却门槛或背刺倍率错误");
        z.rotationYaw = 180;
        h.assertTrue(hit(p, z, 1) == 25, "正面命中不应触发背刺");
        equip(p, WeaponTrait.PRISMA_VERITUX);
        h.assertTrue(hit(p, z, 1) == 20, "巨剑贴身无距离加成");
        z.setPosition(p.posX, p.posY, p.posZ + 3);
        h.assertTrue(hit(p, z, 1) == 25, "巨剑远端增伤错误");
        z.setPosition(p.posX, p.posY, p.posZ + 5.5);
        h.assertTrue(hit(p, z, 1) == 35, "巨剑远端增伤应封顶");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void cleaveCountsOnlyFrontalHits(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        equip(p, WeaponTrait.GRAM_PRIME);
        EntityZombie main = dummy(h, p.getPositionVector().add(new Vec3d(0, 0, 1.5)));
        EntityZombie side = dummy(h, p.getPositionVector().add(new Vec3d(1.2, 0, 1.5)));
        EntityZombie behind = dummy(h, p.getPositionVector().add(new Vec3d(0, 0, -1.5)));
        h.assertTrue(hit(p, main, .8F) == 20 && side.getHealth() == 1000, "冷却未满不应连带伤害");
        h.assertTrue(hit(p, main, 1) == 22 && side.getHealth() < 1000, "格拉姆应按实际扫中的目标增伤");
        h.assertTrue(behind.getHealth() == 1000 && main.getHealth() == 1000, "不应回扫背后或重复击中主目标");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void purgeAndWoundedThreshold(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        EntityZombie z = dummy(h, p.getPositionVector().add(new Vec3d(0, 0, 1.5)));
        equip(p, WeaponTrait.PARACESIS);
        z.addPotionEffect(new PotionEffect(MobEffects.RESISTANCE, 80, 0));
        h.assertTrue(hit(p, z, 1) == 30 && !z.isPotionActive(MobEffects.RESISTANCE), "心智之殁应移除抗性");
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
        EntityPlayerMP p = KuvaTestKit.player(h);
        equip(p, WeaponTrait.SANCTI_MAGISTAR);
        p.setHealth(4);
        EntityZombie z = dummy(h, p.getPositionVector().add(new Vec3d(0, 0, 1.5)));
        EntityWolf pet = new EntityWolf(h.getLevel());
        EntityWolf wild = new EntityWolf(h.getLevel());
        pet.setTamedBy(p);
        for (EntityWolf wolf : new EntityWolf[]{pet, wild}) {
            wolf.setPosition(p.posX + (wolf == pet ? 1 : -1), p.posY, p.posZ);
            wolf.setHealth(2);
            h.getLevel().spawnEntity(wolf);
        }
        hit(p, z, 1);
        h.assertTrue(p.getHealth() == 6 && pet.getHealth() == 4 && wild.getHealth() == 2, "圣洁执法者治疗范围或归属错误");
        LivingDamageEvent.Pre fall = new LivingDamageEvent.Pre(p, DamageSource.FALL, 10);
        SanctiMagistar.onLivingDamage(fall);
        h.assertTrue(fall.getAmount() == 5, "手持时应减免环境伤害");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void reaperUsesEffectiveDamageWithoutCharge(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        equip(p, WeaponTrait.REAPER_PRIME);
        EntityZombie z = dummy(h, p.getPositionVector().add(new Vec3d(0, 0, 1.5)));
        p.setHealth(2);
        hit(p, z, 1);
        h.assertTrue(p.getHealth() == 4, "收割者常规吸血量错误");
        z.setHealth(500);
        hit(p, z, 1);
        h.assertTrue(p.getHealth() == 7, "半血吸血应受单次回复上限约束");
        z.setHealth(1);
        hit(p, z, 1);
        h.assertTrue(Math.abs(p.getHealth() - 7.2F) < .001, "不能按溢出伤害吸血");
        still(p);
        ItemStack scythe = p.getHeldItemMainhand();
        h.assertTrue(scythe.useItemRightClick(p.world, p, EnumHand.MAIN_HAND).getType() != EnumActionResult.SUCCESS
                && !p.isHandActive(), "收割者不应占用右键或抢占副手");
        release(p, 20);
        h.assertTrue(still0(p) && !p.getCooldownTracker().hasCooldown(scythe.getItem()),
                "收割者不再冲刺");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void pennantNeedsFullChargeAndRewardsKills(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        equip(p, WeaponTrait.PENNANT);
        still(p);
        EntityZombie z = dummy(h, p.getPositionVector().add(new Vec3d(0, 0, 1.5)));
        z.setHealth(.1F);
        release(p, 19);
        h.assertTrue(z.isEntityAlive() && !p.getCooldownTracker().hasCooldown(p.getHeldItemMainhand().getItem()),
                "尖幡未蓄满不应消耗冷却或造成伤害");
        release(p, 20);
        h.assertTrue(!z.isEntityAlive() && still0(p) && p.getCooldownTracker().hasCooldown(p.getHeldItemMainhand().getItem()),
                "尖幡回旋未击杀、发生位移或未进入冷却");
        PotionEffect haste = p.getActivePotionEffect(MobEffects.HASTE);
        h.assertTrue(haste != null && haste.getAmplifier() == 4, "回旋击杀应获得急迫");
        h.succeed();
    }

    private static Object slash(EntityLivingBase target) {
        try {
            Field states = WeaponCombatHandler.ElementDotRegistry.class.getDeclaredField("STATES");
            states.setAccessible(true);
            Object dots = ((Map<?, ?>) states.get(null)).get(target.getUniqueID());
            return dots instanceof Map<?, ?> ? ((Map<?, ?>) dots).get("slash") : null;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void pennantHitsVisibleTargetsOnceAllAround(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        equip(p, WeaponTrait.PENNANT);
        EntityZombie behind = dummy(h, p.getPositionVector().add(new Vec3d(0, 0, -2)));
        EntityZombie side = dummy(h, p.getPositionVector().add(new Vec3d(-2, 0, 0)));
        EntityZombie screened = dummy(h, p.getPositionVector().add(new Vec3d(2.8, 0, 0)));
        EntityZombie far = dummy(h, p.getPositionVector().add(new Vec3d(0, 0, 4.35)));
        BlockPos wall = new BlockPos(p.getPositionEyes(1.0F).add(new Vec3d(1.35, 0, 0)));
        IBlockState state = p.world.getBlockState(wall);
        try {
            p.world.setBlockState(wall, Blocks.STONE.getDefaultState());
            release(p, 19);
            h.assertTrue(behind.getHealth() == 1000 && slash(behind) == null, "未蓄满触发了切割");
            release(p, 20);
            Object bleed = slash(behind);
            h.assertTrue(behind.getHealth() < 1000 && side.getHealth() < 1000
                    && bleed != null && slash(side) != null, "背后和侧面的敌人都要触发切割");
            h.assertTrue(screened.getHealth() == 1000 && slash(screened) == null
                    && far.getHealth() == 1000 && slash(far) == null, "不能隔墙或超出四格");
            float health = behind.getHealth();
            behind.hurtResistantTime = 0;
            release(p, 20);
            h.assertTrue(behind.getHealth() == health, "冷却期间不能重复结算");
            clearCooldown(p, p.getHeldItemMainhand().getItem());
            release(p, 20);
            h.assertTrue(behind.getHealth() < health && slash(behind) == bleed, "重复切割只能刷新同一条持续伤害");
        } finally {
            p.world.setBlockState(wall, state);
            WeaponCombatHandler.ElementDotRegistry.clear(behind);
            WeaponCombatHandler.ElementDotRegistry.clear(side);
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void chargedThrustHitsALineAndSkipsTheFlank(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        equip(p, WeaponTrait.DESTREZA_PRIME);
        EntityZombie near = dummy(h, p.getPositionVector().add(new Vec3d(0, 0, 1.55)));
        EntityZombie far = dummy(h, p.getPositionVector().add(new Vec3d(0, 0, 3.65)));
        EntityZombie flank = dummy(h, p.getPositionVector().add(new Vec3d(1.4, 0, 2)));
        release(p, DestrezaPrime.WINDUP - 1);
        h.assertTrue(near.getHealth() == 1000, "刺剑蓄力提前结算");
        release(p, DestrezaPrime.WINDUP);
        h.assertTrue(near.getHealth() < far.getHealth() && far.getHealth() < 1000 && flank.getHealth() == 1000,
                "刺剑首目标高伤、直线贯穿、侧方落空");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void hammersHaveSeparateChargeEffects(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        EntityZombie z = dummy(h, p.getPositionVector().add(new Vec3d(0, 0, 1.5)));
        equip(p, WeaponTrait.KUVA_SHILDEG);
        release(p, 17);
        h.assertTrue(z.getHealth() == 1000, "希尔德蓄力提前结算");
        release(p, 18);
        h.assertTrue(DynamicAttributeManager.has(z, DynamicAttributes.PUNCTURE), "希尔德未施加穿刺");
        equip(p, WeaponTrait.ARCA_TITRON);
        DynamicAttributeManager.apply(p, DynamicAttributes.ARCA_TITRON.createInstance(400, 2));
        z.hurtResistantTime = 0;
        release(p, 15);
        h.assertTrue(DynamicAttributeManager.has(p, DynamicAttributes.ARCA_TITRON), "提前松手不能消耗储能");
        release(p, 16);
        h.assertTrue(!DynamicAttributeManager.has(p, DynamicAttributes.ARCA_TITRON)
                && DynamicAttributeManager.has(z, DynamicAttributes.ELECTRICITY_PARALYSIS), "弧电锤未放电");
        equip(p, WeaponTrait.SANCTI_MAGISTAR);
        p.setHealth(6);
        z.hurtResistantTime = 0;
        release(p, 19);
        h.assertTrue(p.getHealth() == 6, "未蓄满不能治疗");
        release(p, 20);
        h.assertTrue(p.getHealth() > 6 && p.getHealth() <= 10, "重锤命中后应按损血治疗");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void traitsMatchItems(GameTestHelper h) {
        EntityPlayerMP player = KuvaTestKit.player(h);
        for (WeaponTrait trait : WeaponTrait.values()) {
            equip(player, trait);
            h.assertTrue(WeaponTrait.byId(trait.id) == trait && WeaponTrait.of(player.getHeldItemMainhand().getItem()) == trait,
                    "武器注册名或命中编号错误 " + trait);
        }
        h.assertTrue(WeaponTrait.byId(0) == null && WeaponTrait.byId(255) == null, "未知编号应忽略");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void shildegRequiresMainSwing(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        equip(p, WeaponTrait.KUVA_SHILDEG);
        EntityZombie z = dummy(h, p.getPositionVector().add(new Vec3d(0, 0, 1.5)));
        p.resetCooldown();
        p.attackTargetEntityWithCurrentItem(z);
        h.assertTrue(!DynamicAttributeManager.has(z, DynamicAttributes.PUNCTURE), "冷却未满不应穿刺");
        charged(p, z);
        h.assertTrue(DynamicAttributeManager.has(z, DynamicAttributes.PUNCTURE), "主击应读到重置前的冷却");
        DynamicAttributeManager.remove(z, DynamicAttributes.PUNCTURE);
        z.hurtResistantTime = 0;
        z.attackEntityFrom(DamageSource.causePlayerDamage(p), 3);
        h.assertTrue(!DynamicAttributeManager.has(z, DynamicAttributes.PUNCTURE), "挥击结束后不应串给其它伤害");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void vitricaShattersOnce(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        equip(p, WeaponTrait.VITRICA);
        EntityZombie z = dummy(h, p.getPositionVector().add(new Vec3d(0, 0, 1.5)));
        EntityZombie other = dummy(h, z.getPositionVector().add(new Vec3d(1, 0, 0)));
        EntityCow cow = new EntityCow(h.getLevel());
        cow.setLocationAndAngles(z.posX - 1, z.posY, z.posZ, 0, 0);
        h.getLevel().spawnEntity(cow);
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
        EntityPlayerMP p = KuvaTestKit.player(h);
        equip(p, WeaponTrait.ARCA_TITRON);
        Vec3d at = p.getPositionVector().add(new Vec3d(0, 0, 1.5));
        for (int i = 0; i < 6; i++) {
            EntityZombie enemy = dummy(h, at);
            enemy.setHealth(0.1F);
            charged(p, enemy);
            h.assertTrue(DynamicAttributeManager.getAmplifier(p, DynamicAttributes.ARCA_TITRON) == Math.min(i, 4),
                    "弧电充能未按主目标击杀叠至五层");
        }
        EntityZombie target = dummy(h, at);
        p.setSneaking(true);
        charged(p, target);
        h.assertTrue(!DynamicAttributeManager.has(p, DynamicAttributes.ARCA_TITRON), "潜行重击应耗尽充能");
        h.assertTrue(DynamicAttributeManager.has(target, DynamicAttributes.ELECTRICITY_PARALYSIS), "放电应麻痹主目标");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void comboAndCorrosion(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        EntityZombie target = dummy(h, p.getPositionVector().add(new Vec3d(0, 0, 1.5)));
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
        KuvaWeaponUtil.setType(p.getHeldItemMainhand(), "poison");
        charged(p, target);
        h.assertTrue(DynamicAttributeManager.getAmplifier(target, DynamicAttributes.CORROSION) == 6,
                "毒素型灼蚀变体镰应施加七层腐蚀");
        h.succeed();
    }

    private static int remaining(EntityLivingBase entity, DynamicAttribute attribute) {
        return DynamicAttributeManager.getInstances(entity).stream().filter(i -> i.getAttribute() == attribute)
                .mapToInt(i -> i.getDuration()).findFirst().orElse(0);
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void arcaChargesFromAnyKillButNotFromItsOwnBlasts(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        equip(p, WeaponTrait.ARCA_TITRON);
        Vec3d at = p.getPositionVector().add(new Vec3d(0, 0, 1.5));
        dummy(h, at).attackEntityFrom(DamageSource.causePlayerDamage(p), 5000);
        h.assertTrue(DynamicAttributeManager.getAmplifier(p, DynamicAttributes.ARCA_TITRON) == 0,
                "挥击以外的击杀也应充能");
        h.assertTrue(remaining(p, DynamicAttributes.ARCA_TITRON) > 72000, "充能不应按时间流失");
        EntityZombie weak = dummy(h, at);
        weak.setHealth(.1F);
        p.setSneaking(true);
        charged(p, weak);
        p.setSneaking(false);
        h.assertTrue(!weak.isEntityAlive() && !DynamicAttributeManager.has(p, DynamicAttributes.ARCA_TITRON),
                "放电打死主目标不应返还充能");
        DynamicAttributeManager.apply(p, DynamicAttributes.ARCA_TITRON.createInstance(400, 0));
        EntityZombie fragile = dummy(h, at);
        fragile.setHealth(.1F);
        release(p, 16);
        h.assertTrue(!fragile.isEntityAlive() && !DynamicAttributeManager.has(p, DynamicAttributes.ARCA_TITRON),
                "蓄力重击打死的敌人不应返还充能");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void pennantRewardsOnlySpinKills(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        equip(p, WeaponTrait.PENNANT);
        EntityZombie first = dummy(h, p.getPositionVector().add(new Vec3d(0, 0, 1.5)));
        first.setHealth(.1F);
        charged(p, first);
        h.assertTrue(!first.isEntityAlive() && !p.isPotionActive(MobEffects.HASTE), "普通挥击击杀不应获得急迫");
        for (int i = 0; i < 2; i++) {
            dummy(h, p.getPositionVector().add(new Vec3d(i == 0 ? 1.5 : -1.5, 0, 0))).setHealth(.1F);
        }
        release(p, 20);
        PotionEffect haste = p.getActivePotionEffect(MobEffects.HASTE);
        h.assertTrue(haste != null && haste.getAmplifier() == 4 && haste.getDuration() == 200,
                "回旋击杀两名敌人应获得 10 秒急迫 V");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void macheteLeavesCarriedItemsAlone(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        equip(p, WeaponTrait.MACHETE);
        EntityZombie z = dummy(h, p.getPositionVector().add(new Vec3d(0, 0, 1.5)));
        z.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND, 10));
        z.setDropChance(EntityEquipmentSlot.MAINHAND, 2.0F);
        z.attackEntityFrom(DamageSource.causePlayerDamage(p), 5000);
        int diamonds = 0;
        for (EntityItem drop : h.getLevel().getEntitiesWithinAABB(EntityItem.class, z.getEntityBoundingBox().grow(3))) {
            if (drop.getItem().getItem() == Items.DIAMOND) diamonds += drop.getItem().getCount();
            h.assertTrue(drop.getItem().getCount() <= drop.getItem().getMaxStackSize(), "掉落不能超出堆叠上限");
            drop.setDead();
        }
        h.assertTrue(!z.isEntityAlive() && diamonds == 10, "生物捡来的物品不能跟着翻倍，实际 " + diamonds);
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void macheteSkipsSaddleChestAndCarriedBlock(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        equip(p, WeaponTrait.MACHETE);
        EntityPig pig = new EntityPig(h.getLevel());
        pig.setSaddled(true);
        EntityDonkey donkey = new EntityDonkey(h.getLevel());
        donkey.setChested(true);
        EntityEnderman enderman = new EntityEnderman(h.getLevel());
        enderman.setHeldBlockState(Blocks.DIRT.getDefaultState());
        EntityLiving[] mobs = {pig, donkey, enderman};
        Vec3d at = p.getPositionVector().add(new Vec3d(0, 0, 1.5));
        for (EntityLiving mob : mobs) {
            mob.setLocationAndAngles(at.x, at.y, at.z, 0, 0);
            mob.setNoAI(true);
            h.getLevel().spawnEntity(mob);
            mob.attackEntityFrom(DamageSource.causePlayerDamage(p), 5000);
        }
        Item chest = Item.getItemFromBlock(Blocks.CHEST);
        Item dirtItem = Item.getItemFromBlock(Blocks.DIRT);
        int saddles = 0, chests = 0, dirt = 0;
        for (EntityItem drop : h.getLevel().getEntitiesWithinAABB(EntityItem.class, pig.getEntityBoundingBox().grow(4))) {
            ItemStack stack = drop.getItem();
            if (stack.getItem() == Items.SADDLE) saddles += stack.getCount();
            if (stack.getItem() == chest) chests += stack.getCount();
            if (stack.getItem() == dirtItem) dirt += stack.getCount();
            drop.setDead();
        }
        h.assertTrue(saddles == 1 && chests == 1 && dirt == 1,
                "鞍、驮箱、末影人搬的方块不能翻倍，实际 " + saddles + " / " + chests + " / " + dirt);
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void paracesisResetsLichAdaptation(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        KuvaMasterEntity lich = (KuvaMasterEntity) KuvaLichEntities.KUVA_MASTER.get().newInstance(h.getLevel());
        lich.setPosition(p.posX, p.posY, p.posZ + 2);
        lich.setNoAI(true);
        h.getLevel().spawnEntity(lich);
        try {
            for (int i = 0; i < 3; i++) lich.applyResistance(DamageSource.causePlayerDamage(p), 10);
            h.assertTrue(lich.getAdaptPacked() != 0, "测试前提：玄骸应已适应近战");
            equip(p, WeaponTrait.PARACESIS);
            h.assertTrue(hit(p, lich, .5F) == 20 && lich.getAdaptPacked() != 0, "冷却未满不应清除适应");
            h.assertTrue(hit(p, lich, 1) == 30 && lich.getAdaptPacked() == 0, "心智之殁应清除玄骸的适应层数");
        } finally {
            lich.setDead();
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "kl_cfg_trait_limit")
    public static void secondarySharesBudget(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        KuvaTestKit.override(ModConfig.KUVA_LICH.splashMaxTargets, 1);
        EntityZombie a = dummy(h, p.getPositionVector().add(new Vec3d(0, 0, 1.5)));
        EntityZombie b = dummy(h, p.getPositionVector().add(new Vec3d(1, 0, 1.5)));
        h.assertTrue(!WeaponCombatHandler.secondaryHit(p, a, Float.NaN), "非有限伤害不应占名额");
        h.assertTrue(WeaponCombatHandler.secondaryHit(p, a, 10), "首次附伤应生效");
        h.assertTrue(!WeaponCombatHandler.secondaryHit(p, b, 10), "同刻不能超出名额");
        h.assertTrue(!WeaponCombatHandler.isApplyingSplash() && WeaponCombatHandler.splashMainTarget() == null,
                "附伤结束未复位");
        h.succeed();
    }

    @AfterBatch(batch = BATCH)
    public static void afterBatch(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    @AfterBatch(batch = "kl_cfg_trait_limit")
    public static void resetBudget(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }
}
