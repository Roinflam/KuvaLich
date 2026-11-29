package pers.roinflam.kuvalich.mixin;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pers.roinflam.kuvalich.base.item.AbstractRequiemCard;

/**
 * 安魂卡的稀有度跟着剩余次数变，稀有度组件表达不了，在这里按耐久现算。
 * 和以前一样不吃附魔带来的升档。Mojmap 名，由 Mixin 重映射
 */
@Mixin(ItemStack.class)
public abstract class MixinItemStackRarity {

    @Inject(method = "getRarity()Lnet/minecraft/world/item/Rarity;", at = @At("HEAD"), cancellable = true)
    private void kuvalich$cardRarity(CallbackInfoReturnable<Rarity> cir) {
        ItemStack self = (ItemStack) (Object) this;
        if (self.getItem() instanceof AbstractRequiemCard card) {
            cir.setReturnValue(card.rarityFor(self));
        }
    }
}
