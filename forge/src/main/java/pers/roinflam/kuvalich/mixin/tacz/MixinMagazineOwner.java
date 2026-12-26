package pers.roinflam.kuvalich.mixin.tacz;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.tacz.guns.api.item.gun.AbstractGunItem;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pers.roinflam.kuvalich.compat.tacz.WarframeTaczBridge;

// TaCZ 自己声明的方法，写明文名。算弹匣上限时它不给射手，护甲、副手、饰品上的弹匣卡就不知道该算谁的。
@Mixin(value = AbstractGunItem.class, remap = false)
public abstract class MixinMagazineOwner {
    @WrapOperation(method = "canReload", require = 0, at = @At(value = "INVOKE",
            target = "Lcom/tacz/guns/util/AttachmentDataUtils;getAmmoCountWithAttachment(Lnet/minecraft/world/item/ItemStack;Lcom/tacz/guns/resource/pojo/data/gun/GunData;)I"))
    private int kuvalich$reloader(ItemStack gun, GunData data, Operation<Integer> original, @Local(argsOnly = true) LivingEntity shooter) {
        return WarframeTaczBridge.asShooter(shooter, () -> original.call(gun, data));
    }

    // TaCZ 的创造模式换弹匣会直接重算装弹量。两个版本的合成方法编号不同，按完整签名限定。
    @WrapOperation(method = {
            "lambda$dropAllAmmo$3(Lnet/minecraft/world/item/ItemStack;ILnet/minecraft/world/entity/player/Player;Lcom/tacz/guns/resource/index/CommonGunIndex;)V",
            "lambda$dropAllAmmo$4(Lnet/minecraft/world/item/ItemStack;ILnet/minecraft/world/entity/player/Player;Lcom/tacz/guns/resource/index/CommonGunIndex;)V"
    }, require = 0, at = @At(value = "INVOKE",
            target = "Lcom/tacz/guns/util/AttachmentDataUtils;getAmmoCountWithAttachment(Lnet/minecraft/world/item/ItemStack;Lcom/tacz/guns/resource/pojo/data/gun/GunData;)I"))
    private int kuvalich$refit(ItemStack gun, GunData data, Operation<Integer> original, @Local(argsOnly = true) Player shooter) {
        return WarframeTaczBridge.asShooter(shooter, () -> original.call(gun, data));
    }
}
