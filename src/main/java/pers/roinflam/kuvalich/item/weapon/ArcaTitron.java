package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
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
import com.github.bsideup.jabel.Desugar;
import pers.roinflam.kuvalich.mc112.attr.Operation;

/**
 * 阿卡提龙（1.20.1版本，使用动态属性系统）
 * Arca Titron (1.20.1 version, using dynamic attribute system)
 */
@EventBusSubscriber
public class ArcaTitron extends ChargedKuvaWeapon {
    private static final ThreadLocal<Discharge> DISCHARGED = new ThreadLocal<>();

    private @Desugar record Discharge(int target, long tick) {
    }

    public ArcaTitron() {
        super(16, 64);
    }

    @Override
    public ItemStack getBaseAttribute(ItemStack itemStack) {
        double damage = RandomUtil.percentageChance(95) ? 1.0 : RandomUtil.getInt(80, 120) / 100.0;
        return setBaseWeaponAttribute(itemStack, damage, 0.24, 2.0, 0.38);
    }

    // 原作充能不随时间流失，只在死亡、下线、换维度时随动态属性一起清掉。
    static void charge(EntityPlayer player) {
        int next = Math.min(4, DynamicAttributeManager.getAmplifier(player, DynamicAttributes.ARCA_TITRON) + 1);
        DynamicAttributeManager.apply(player, DynamicAttributes.ARCA_TITRON.createInstance(Integer.MAX_VALUE, next));
    }

    /** 主手持锤时的击杀都算，放电、重击和下坠重击打死的不算。 */
    static boolean chargesOnKill(EntityPlayer player, EntityLivingBase victim) {
        if (victim == player || !(player.getHeldItemMainhand().getItem() instanceof ArcaTitron)
                || WeaponCombatHandler.isApplyingSplash() || MeleeHit.friendly(player, victim)) return false;
        Discharge discharge = DISCHARGED.get();
        return discharge == null || discharge.target() != victim.getEntityId() || discharge.tick() != victim.world.getTotalWorldTime();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, order = 6)
    public static void onLivingDeath(LivingDeathEvent event) {
        EntityLivingBase victim = event.getEntity();
        if (victim.world.isRemote || !(event.getSource().getTrueSource() instanceof EntityPlayer player)) return;
        if (chargesOnKill(player, victim)) charge(player);
        DISCHARGED.remove();
    }

    static boolean strike(MeleeHit hit) {
        int charges = Math.min(5, DynamicAttributeManager.getAmplifier(hit.player(), DynamicAttributes.ARCA_TITRON) + 1);
        if (charges == 0 || !(hit.descending() || hit.player().isSneaking())) return false;
        DynamicAttributeManager.remove(hit.player(), DynamicAttributes.ARCA_TITRON);
        DISCHARGED.set(new Discharge(hit.target().getEntityId(), hit.target().world.getTotalWorldTime()));
        DynamicAttributeManager.apply(hit.target(), DynamicAttributes.ELECTRICITY_PARALYSIS.createInstance(20, 0));
        for (EntityLivingBase nearby : hit.around(2.5 + charges * 0.5, 5)) {
            if (hit.secondary(nearby, 0.3F + charges * 0.1F) && nearby.isEntityAlive()) {
                DynamicAttributeManager.apply(nearby, DynamicAttributes.ELECTRICITY_PARALYSIS.createInstance(20, 0));
            }
        }
        hit.bonus(charges * 0.25F);
        return true;
    }

    // Forge 加在 Item 上的方法，故意不写 @Override：Forge 上照样是覆写，别的加载器上由平台那边转调
    public boolean canDisableShield(ItemStack stack, ItemStack shield, EntityLivingBase entity, EntityLivingBase attacker) {
        return true;
    }

    @Override
    int heavy(EntityPlayer player, float power) {
        int charges = Math.max(0, Math.min(5, DynamicAttributeManager.getAmplifier(player, DynamicAttributes.ARCA_TITRON) + 1));
        int hits = 0;
        for (EntityLivingBase target : MeleeHit.ahead(player, null, 3.75 + charges * .4, 1.7 + charges * .35, 6)) {
            if (!connect(player, target, power * (1.45F + charges * .25F))) continue;
            if (hits == 0 && charges > 0) DynamicAttributeManager.remove(player, DynamicAttributes.ARCA_TITRON);
            hits++;
            if (target.isEntityAlive() && MeleeHit.enemy(player, target)) {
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
    public Operation getMovementSpeedOperation() {
        return Operation.MULTIPLY_BASE;
    }
}
