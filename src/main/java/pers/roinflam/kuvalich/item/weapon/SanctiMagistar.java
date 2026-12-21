package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.util.DamageSource;
import pers.roinflam.kuvalich.mc112.damage.DamageTags;
import pers.roinflam.kuvalich.mc112.damage.DamageTypes;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.LivingDamageEvent;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.entity.KuvaMasterEntity;
import pers.roinflam.kuvalich.utils.AttributesUtil;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;
import pers.roinflam.kuvalich.utils.RandomUtil;

import javax.annotation.Nonnull;
import pers.roinflam.kuvalich.mc112.attr.Operation;

/**
 * 圣教权杖
 * Sancti Magistar
 */
@EventBusSubscriber
public class SanctiMagistar extends ChargedKuvaWeapon {

    public SanctiMagistar() {
        super(20, 80);
    }

    @Override
    public ItemStack getBaseAttribute(ItemStack itemStack) {
        double damage = RandomUtil.percentageChance(95) ? 1.0 : RandomUtil.getInt(80, 120) / 100.0;
        return setBaseWeaponAttribute(itemStack, damage, 0.30, 2.0, 0.20);
    }

    static boolean strike(MeleeHit hit) {
        return heal(hit.player(), hit.target(), hit.effectiveDamage() * 0.1F);
    }

    private static boolean heal(EntityPlayer player, EntityLivingBase excluded, float heal) {
        player.heal(Math.min(heal, player.getMaxHealth() * 0.2F));
        boolean shared = false;
        for (EntityLivingBase ally : MeleeHit.nearby(player, player, 8, 5, e ->
                e != excluded && e.getHealth() < e.getMaxHealth() && (
                        player.isOnSameTeam(e)
                        || (e instanceof IEntityOwnable pet && player.getUniqueID().equals(pet.getOwnerId()))
                        || (e instanceof KuvaMasterEntity lich && lich.isAlly()
                            && player.getUniqueID().equals(lich.getAllyOwnerUUID()))))) {
            ally.heal(Math.min(heal, ally.getMaxHealth() * 0.2F));
            shared = true;
        }
        return shared;
    }

    @SubscribeEvent(order = 2)
    public static void onLivingDamage(LivingDamageEvent.Pre event) {
        DamageSource source = event.getSource();
        // 1.12.2 的 /kill 也走 outOfWorld，一条就把两种都排除了
        if (!event.getEntity().world.isRemote && source.getTrueSource() == null && source.getImmediateSource() == null
                && !DamageTags.isType(source, DamageTypes.FELL_OUT_OF_WORLD)
                && event.getEntity().getHeldItemMainhand().getItem() instanceof SanctiMagistar) {
            event.setAmount(event.getAmount() * 0.5F);
        }
    }

    // Forge 加在 Item 上的方法，故意不写 @Override：Forge 上照样是覆写，别的加载器上由平台那边转调
    public boolean canDisableShield(ItemStack stack, ItemStack shield, EntityLivingBase entity, EntityLivingBase attacker) {
        return true;
    }

    @Override
    int heavy(EntityPlayer player, float power) {
        float loss = 0;
        int hits = 0;
        for (EntityLivingBase target : MeleeHit.ahead(player, null, 4, 2.25, 6)) {
            float before = target.getHealth();
            if (!connect(player, target, power * 1.55F)) continue;
            hits++;
            loss += Math.max(0, before - target.getHealth());
        }
        if (loss > 0) heal(player, null, loss * .15F);
        return hits;
    }

    @Override
    public double getAttackDamageAmount(ItemStack itemStack) {
        return AttributesUtil.getDamage(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackDamageSanctiMagistar.get()));
    }

    @Override
    public double getAttackSpeedAmount(ItemStack itemStack) {
        return AttributesUtil.getDamageSpeed(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackSpeedSanctiMagistar.get(), 2));
    }

    @Override
    public double getMovementSpeedAmount(ItemStack itemStack) {
        return Math.min(0, -1 + KuvaWeaponUtil.getMagnification(itemStack,
                1 + ModConfig.KUVA_WEAPON.movementSpeedSanctiMagistar.get(), 2));
    }

    @Override
    public Operation getMovementSpeedOperation() {
        return Operation.MULTIPLY_BASE;
    }
}