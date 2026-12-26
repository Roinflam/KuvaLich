package pers.roinflam.kuvalich.mixin.tacz;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import pers.roinflam.kuvalich.compat.tacz.WarframeTaczBridge;

// TaCZ 的配件事件不带射手和枪，监听器还可能嵌套刷新另一把枪。只在这次回调期间借用这两个值。
@Mixin(targets = "com.tacz.guns.resource.modifier.AttachmentPropertyManager", remap = false)
public abstract class MixinAttachmentPropertyContext {
    // postChangeEvent 由 TaCZ 声明，保留原名。
    @WrapMethod(method = "postChangeEvent", require = 0)
    private static void kuvalich$withGun(LivingEntity shooter, ItemStack gun, Operation<Void> original) {
        LivingEntity previousShooter = WarframeTaczBridge.getCacheContextShooter();
        ItemStack previousGun = WarframeTaczBridge.getCacheContextGunItem();
        WarframeTaczBridge.setCacheContextShooter(shooter);
        WarframeTaczBridge.setCacheContextGunItem(gun);
        try {
            original.call(shooter, gun);
        } finally {
            WarframeTaczBridge.clearCacheContext();
            if (previousShooter != null) WarframeTaczBridge.setCacheContextShooter(previousShooter);
            if (previousGun != null) WarframeTaczBridge.setCacheContextGunItem(previousGun);
        }
    }
}
