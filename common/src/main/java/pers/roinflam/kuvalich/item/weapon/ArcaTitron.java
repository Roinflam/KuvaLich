package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.EventPriority;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.LivingDeathEvent;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.dynamicattribute.DynamicAttributeManager;
import pers.roinflam.kuvalich.dynamicattribute.DynamicAttributes;
import pers.roinflam.kuvalich.module.weapon.WeaponCombatHandler;
import pers.roinflam.kuvalich.utils.AttributesUtil;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;
import pers.roinflam.kuvalich.utils.RandomUtil;

import javax.annotation.Nonnull;

/**
 * 阿卡提龙（1.20.1版本，使用动态属性系统）
 * Arca Titron (1.20.1 version, using dynamic attribute system)
 */
@EventBusSubscriber
public class ArcaTitron extends ChargedKuvaWeapon {
    private static final ThreadLocal<Discharge> DISCHARGED = new ThreadLocal<>();

    private record Discharge(int target, long tick) {
    }

    public ArcaTitron(@Nonnull Properties properties) {
        super(properties, 16, 64);
    }

    @Override
    public ItemStack getBaseAttribute(ItemStack itemStack) {
        double damage = RandomUtil.percentageChance(95) ? 1.0 : RandomUtil.getInt(80, 120) / 100.0;
        return setBaseWeaponAttribute(itemStack, damage, 0.24, 2.0, 0.38);
    }

    // 原作充能不随时间流失，只在死亡、下线、换维度时随动态属性一起清掉。
    static void charge(Player player) {
        int next = Math.min(4, DynamicAttributeManager.getAmplifier(player, DynamicAttributes.ARCA_TITRON) + 1);
        DynamicAttributeManager.apply(player, DynamicAttributes.ARCA_TITRON.createInstance(Integer.MAX_VALUE, next));
    }

    /** 主手持锤时的击杀都算，放电、重击和下坠重击打死的不算。 */
    static boolean chargesOnKill(Player player, LivingEntity victim) {
        if (victim == player || !(player.getMainHandItem().getItem() instanceof ArcaTitron)
                || WeaponCombatHandler.isApplyingSplash() || MeleeHit.friendly(player, victim)) return false;
        Discharge discharge = DISCHARGED.get();
        return discharge == null || discharge.target() != victim.getId() || discharge.tick() != victim.level().getGameTime();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, order = 6)
    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || !(event.getSource().getEntity() instanceof Player player)) return;
        if (chargesOnKill(player, victim)) charge(player);
        DISCHARGED.remove();
    }

    static boolean strike(MeleeHit hit) {
        int charges = Math.min(5, DynamicAttributeManager.getAmplifier(hit.player(), DynamicAttributes.ARCA_TITRON) + 1);
        if (charges == 0 || !(hit.descending() || hit.player().isShiftKeyDown())) return false;
        DynamicAttributeManager.remove(hit.player(), DynamicAttributes.ARCA_TITRON);
        DISCHARGED.set(new Discharge(hit.target().getId(), hit.target().level().getGameTime()));
        DynamicAttributeManager.apply(hit.target(), DynamicAttributes.ELECTRICITY_PARALYSIS.createInstance(20, 0));
        for (LivingEntity nearby : hit.around(2.5 + charges * 0.5, 5)) {
            if (hit.secondary(nearby, 0.3F + charges * 0.1F) && nearby.isAlive()) {
                DynamicAttributeManager.apply(nearby, DynamicAttributes.ELECTRICITY_PARALYSIS.createInstance(20, 0));
            }
        }
        hit.bonus(charges * 0.25F);
        return true;
    }

    // Forge 加在 Item 上的方法，故意不写 @Override：Forge 上照样是覆写，别的加载器上由平台那边转调
    public boolean canDisableShield(ItemStack stack, ItemStack shield, LivingEntity entity, LivingEntity attacker) {
        return true;
    }

    @Override
    int heavy(Player player, float power) {
        int charges = Math.max(0, Math.min(5, DynamicAttributeManager.getAmplifier(player, DynamicAttributes.ARCA_TITRON) + 1));
        int hits = 0;
        for (LivingEntity target : MeleeHit.ahead(player, null, 3.75 + charges * .4, 1.7 + charges * .35, 6)) {
            if (!connect(player, target, power * (1.45F + charges * .25F))) continue;
            if (hits == 0 && charges > 0) DynamicAttributeManager.remove(player, DynamicAttributes.ARCA_TITRON);
            hits++;
            if (target.isAlive() && MeleeHit.enemy(player, target)) {
                DynamicAttributeManager.apply(target, DynamicAttributes.ELECTRICITY_PARALYSIS.createInstance(12 + charges * 5, 0));
            }
        }
        return hits;
    }

    @Override
    public double getAttackDamageAmount(ItemStack itemStack) {
        return AttributesUtil.getDamage(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackDamageArcaTitron.get()));
    }

    @Override
    public double getAttackSpeedAmount(ItemStack itemStack) {
        return AttributesUtil.getDamageSpeed(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackSpeedArcaTitron.get(), 2));
    }

    @Override
    public double getMovementSpeedAmount(ItemStack itemStack) {
        return Math.min(0, -1 + KuvaWeaponUtil.getMagnification(itemStack,
                1 + ModConfig.KUVA_WEAPON.movementSpeedArcaTitron.get(), 2));
    }

    @Override
    public AttributeModifier.Operation getMovementSpeedOperation() {
        return AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
    }
}
