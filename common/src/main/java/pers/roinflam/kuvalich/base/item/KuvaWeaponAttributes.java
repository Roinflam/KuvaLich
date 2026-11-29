package pers.roinflam.kuvalich.base.item;

import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/**
 * 赤毒武器按物品上的数据现算的属性修饰符，只在主手生效。
 * <p>
 * 不写进物品的 {@code attribute_modifiers} 组件：倍率、配置一改就得跟着重写，旧存档的武器上也没有这个组件。
 * 两个加载器各自在算物品属性的地方调这里。</p>
 */
public final class KuvaWeaponAttributes {

    private KuvaWeaponAttributes() {
    }

    /** 不是赤毒武器给 {@link ItemAttributeModifiers#EMPTY}；每次调用都新算，不缓存 */
    public static ItemAttributeModifiers compute(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof AbstractKuvaWeapon weapon)) {
            return ItemAttributeModifiers.EMPTY;
        }
        ItemAttributeModifiers.Builder builder = ItemAttributeModifiers.builder();
        weapon.addWeaponModifiers(stack, (attribute, modifier) -> builder.add(attribute, modifier, EquipmentSlotGroup.MAINHAND));
        return builder.build();
    }
}
