package pers.roinflam.kuvalich.mixin.logic.combat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pers.roinflam.kuvalich.base.item.KuvaWeaponAttributes;

/**
 * 赤毒武器按物品现算的属性。原版两个 {@code forEachModifier} 在物品上没有 attribute_modifiers 组件时读物品的默认修饰符，
 * 这里把它换成默认的加上 {@link KuvaWeaponAttributes#compute} 的：同 id 的（攻击力、攻速）替换，其余追加，
 * 和 NeoForge 那边 ItemAttributeModifierEvent 里 replaceModifier 的结果一样。附魔的修饰符照常接在后面。
 * 物品上手动加了 attribute_modifiers 组件的照原版以组件为准。
 */
@Mixin(ItemStack.class)
public abstract class KuvaWeaponAttributesMixin {

    @WrapOperation(method = {
            "forEachModifier(Lnet/minecraft/world/entity/EquipmentSlotGroup;Ljava/util/function/BiConsumer;)V",
            "forEachModifier(Lnet/minecraft/world/entity/EquipmentSlot;Ljava/util/function/BiConsumer;)V"},
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/item/Item;getDefaultAttributeModifiers()Lnet/minecraft/world/item/component/ItemAttributeModifiers;"))
    private ItemAttributeModifiers kuvalich$weaponModifiers(Item item, Operation<ItemAttributeModifiers> original) {
        ItemAttributeModifiers defaults = original.call(item);
        ItemAttributeModifiers weapon = KuvaWeaponAttributes.compute((ItemStack) (Object) this);
        if (weapon.modifiers().isEmpty()) {
            return defaults;
        }
        ItemAttributeModifiers merged = defaults;
        for (ItemAttributeModifiers.Entry entry : weapon.modifiers()) {
            merged = merged.withModifierAdded(entry.attribute(), entry.modifier(), entry.slot());
        }
        return merged;
    }
}
