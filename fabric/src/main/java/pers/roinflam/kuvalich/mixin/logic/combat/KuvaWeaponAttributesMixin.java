package pers.roinflam.kuvalich.mixin.logic.combat;

import com.google.common.collect.Multimap;
import net.fabricmc.fabric.api.item.v1.FabricItem;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import pers.roinflam.kuvalich.base.item.AbstractKuvaWeapon;

/**
 * 开光武器按物品算的属性。common 里写的是 Forge 那个签名 {@code getAttributeModifiers(EquipmentSlot, ItemStack)}（不带 @Override，
 * Forge 上是覆写）；Fabric API 的同义方法参数顺序反过来，{@code ItemStack.getAttributeModifiers} 调的是它，这里转过去。
 * 棱镜真理覆写的是 Forge 那个签名、里面调 super，虚调用照样落到它那份。
 */
@Mixin(value = AbstractKuvaWeapon.class, remap = false)
public abstract class KuvaWeaponAttributesMixin implements FabricItem {

    @Override
    public Multimap<Attribute, AttributeModifier> getAttributeModifiers(ItemStack stack, EquipmentSlot slot) {
        return ((AbstractKuvaWeapon) (Object) this).getAttributeModifiers(slot, stack);
    }
}
