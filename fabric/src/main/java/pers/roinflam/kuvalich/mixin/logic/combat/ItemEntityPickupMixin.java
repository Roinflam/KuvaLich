package pers.roinflam.kuvalich.mixin.logic.combat;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.ItemEntityPickupEvent;

/** 捡起掉落物的两个事件，只在服务端发。 */
@Mixin(ItemEntity.class)
public abstract class ItemEntityPickupMixin {

    @Shadow
    private int pickupDelay;

    /*
     * 捡之前：Forge 的位置在判完 pickupDelay 之后、判「是不是发给这个玩家的」之前，所以没收能拿走发给别人的掉落物，
     * 这是 Forge 上的现状，照样保留。原版 HEAD 之后先取物品再判 pickupDelay，中间没有别的副作用，挂 HEAD 等价。
     */
    @Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
    private void kuvalich$pickupPre(Player player, CallbackInfo ci) {
        ItemEntity self = (ItemEntity) (Object) this;
        if (self.level().isClientSide || pickupDelay > 0) {
            return;
        }
        if (KuvaBus.post(new ItemEntityPickupEvent.Pre(player, self)).isCanceled()) {
            ci.cancel();
        }
    }

    // playerTouch 里只有一次 Inventory.add（偏移 60）；add 会就地扣数量，先留一份
    @Inject(method = "playerTouch",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;add(Lnet/minecraft/world/item/ItemStack;)Z"))
    private void kuvalich$rememberStack(Player player, CallbackInfo ci, @Local(index = 2) ItemStack stack,
                                        @Share("kuvalich$beforePickup") LocalRef<ItemStack> before) {
        before.set(stack.copy());
    }

    // 捡到之后：在 take 之前（偏移 70），和 Forge 一样拿实际捡走的数量
    @Inject(method = "playerTouch",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;take(Lnet/minecraft/world/entity/Entity;I)V"))
    private void kuvalich$pickupPost(Player player, CallbackInfo ci, @Local(index = 2) ItemStack stack,
                                     @Share("kuvalich$beforePickup") LocalRef<ItemStack> before) {
        ItemStack picked = before.get();
        if (picked == null) {
            return;
        }
        picked.setCount(picked.getCount() - stack.getCount());
        KuvaBus.post(new ItemEntityPickupEvent.Post(player, (ItemEntity) (Object) this, picked));
    }
}
