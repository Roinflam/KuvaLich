package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.LivingDamageEvent;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.entity.KuvaMasterEntity;
import pers.roinflam.kuvalich.module.weapon.CleaveLedger;
import pers.roinflam.kuvalich.utils.AttributesUtil;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;
import pers.roinflam.kuvalich.utils.RandomUtil;

import javax.annotation.Nonnull;

/**
 * 圣教权杖
 * Sancti Magistar
 */
@EventBusSubscriber
public class SanctiMagistar extends ChargedKuvaWeapon {

    public SanctiMagistar(@Nonnull Item.Properties properties) {
        super(properties, 20, 80);
    }

    @Override
    public ItemStack getBaseAttribute(ItemStack itemStack) {
        double damage = RandomUtil.percentageChance(95) ? 1.0 : RandomUtil.getInt(80, 120) / 100.0;
        return setBaseWeaponAttribute(itemStack, damage, 0.30, 2.0, 0.20);
    }

    static boolean strike(MeleeHit hit) {
        Player player = hit.player();
        return heal(player, hit.target(), CleaveLedger.heal(player, hit.effectiveDamage() * 0.1F, player.getMaxHealth() * 0.2F));
    }

    private static boolean heal(Player player, LivingEntity excluded, float heal) {
        player.heal(Math.min(heal, player.getMaxHealth() * 0.2F));
        boolean shared = false;
        for (LivingEntity ally : MeleeHit.nearby(player, player, 8, 5, e ->
                e != excluded && e.getHealth() < e.getMaxHealth() && (
                        player.isAlliedTo(e)
                        || (e instanceof OwnableEntity pet && player.getUUID().equals(pet.getOwnerUUID()))
                        || (e instanceof KuvaMasterEntity lich && lich.isAlly()
                            && player.getUUID().equals(lich.getAllyOwnerUUID()))))) {
            ally.heal(Math.min(heal, ally.getMaxHealth() * 0.2F));
            shared = true;
        }
        return shared;
    }

    @SubscribeEvent(order = 2)
    public static void onLivingDamage(LivingDamageEvent.Pre event) {
        DamageSource source = event.getSource();
        if (!event.getEntity().level().isClientSide && source.getEntity() == null && source.getDirectEntity() == null
                && !source.is(DamageTypes.GENERIC_KILL) && !source.is(DamageTypes.FELL_OUT_OF_WORLD)
                && event.getEntity().getMainHandItem().getItem() instanceof SanctiMagistar) {
            event.setAmount(event.getAmount() * 0.5F);
        }
    }

    // Forge 加在 Item 上的方法，故意不写 @Override：Forge 上照样是覆写，别的加载器上由平台那边转调
    public boolean canDisableShield(ItemStack stack, ItemStack shield, LivingEntity entity, LivingEntity attacker) {
        return true;
    }

    @Override
    int heavy(Player player, float power) {
        float loss = 0;
        int hits = 0;
        for (LivingEntity target : MeleeHit.ahead(player, null, 4, 2.25, 6)) {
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
    public AttributeModifier.Operation getMovementSpeedOperation() {
        return AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
    }
}