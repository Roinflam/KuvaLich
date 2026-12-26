package pers.roinflam.kuvalich.mixin.tacz;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tacz.guns.item.ModernKineticGunScriptAPI;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import pers.roinflam.kuvalich.compat.tacz.WarframeTaczBridge;

@Mixin(value = ModernKineticGunScriptAPI.class, remap = false)
public abstract class MixinMagazineScript {
    @Shadow private LivingEntity shooter;

    @WrapOperation(method = {"getNeededAmmoAmount", "getMaxAmmoCount", "putAmmoInMagazine"}, require = 0, at = @At(value = "INVOKE",
            target = "Lcom/tacz/guns/util/AttachmentDataUtils;getAmmoCountWithAttachment(Lnet/minecraft/world/item/ItemStack;Lcom/tacz/guns/resource/pojo/data/gun/GunData;)I"))
    private int kuvalich$loader(ItemStack gun, GunData data, Operation<Integer> original) {
        return WarframeTaczBridge.asShooter(shooter, () -> original.call(gun, data));
    }
}
