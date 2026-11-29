package pers.roinflam.kuvalich.forge;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import pers.roinflam.kuvalich.base.item.KuvaWeaponAttributes;

/**
 * 赤毒武器的属性修饰符：物品上不写组件，每次算物品属性时现算（见 {@link KuvaWeaponAttributes}）。
 * <p>
 * 攻击力、攻速换掉物品默认的那两条（id 沿用原版的，提示框才会显示成绿字合计），其余各条加上。
 * 挂最高档：1.20.1 这些是物品自己给的默认值，别的模组的监听看到的应当已经带着它们。
 * </p>
 */
public final class ForgeWeaponAttributes {

    private ForgeWeaponAttributes() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ItemAttributeModifierEvent.class,
                ForgeWeaponAttributes::onItemAttributeModifiers);
    }

    private static void onItemAttributeModifiers(ItemAttributeModifierEvent event) {
        ItemAttributeModifiers computed = KuvaWeaponAttributes.compute(event.getItemStack());
        for (ItemAttributeModifiers.Entry entry : computed.modifiers()) {
            if (entry.modifier().is(Item.BASE_ATTACK_DAMAGE_ID) || entry.modifier().is(Item.BASE_ATTACK_SPEED_ID)) {
                event.replaceModifier(entry.attribute(), entry.modifier(), entry.slot());
            } else {
                event.addModifier(entry.attribute(), entry.modifier(), entry.slot());
            }
        }
    }
}
