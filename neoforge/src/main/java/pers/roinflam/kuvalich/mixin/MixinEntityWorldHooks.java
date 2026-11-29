package pers.roinflam.kuvalich.mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.base.entity.AbstractKuva;

/**
 * 赤毒实体进出世界的回调。两个方法是 NeoForge 加在 Entity 上的（1.21.1 改名 onAddedToLevel / onRemovedFromLevel），
 * 原来子类覆写时都是先调 super 再做自己的事，所以注在 TAIL。
 * 不能在子类里直接覆写：NeoForge 的实现要置 isAddedToLevel，覆写漏调 super 就改了它的行为。
 */
@Mixin(Entity.class)
public abstract class MixinEntityWorldHooks {

    @Inject(method = "onAddedToLevel", at = @At("TAIL"))
    private void kuvalich$afterAddedToWorld(CallbackInfo ci) {
        if ((Object) this instanceof AbstractKuva kuva) {
            kuva.kuvaAddedToWorld();
        }
    }

    @Inject(method = "onRemovedFromLevel", at = @At("TAIL"))
    private void kuvalich$afterRemovedFromWorld(CallbackInfo ci) {
        if ((Object) this instanceof AbstractKuva kuva) {
            kuva.kuvaRemovedFromWorld();
        }
    }
}
