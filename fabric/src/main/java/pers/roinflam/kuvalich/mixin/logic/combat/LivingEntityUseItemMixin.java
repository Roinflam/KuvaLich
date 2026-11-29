package pers.roinflam.kuvalich.mixin.logic.combat;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.LivingEntityUseItemEvent;

/**
 * 开始使用物品、使用中每 tick 两个事件（Tick 两端都发）。
 * <p>
 * Forge 改了 {@code updateUsingItem} 三处：先发 Tick 事件把返回值写回剩余时间（取消得 -1），剩余不到 1 不调 {@code onUseTick}，
 * 减一之后不到 1（原版是恰好为 0）就结束使用。负射速靠取消 Tick 让弓当场放下，后两处不照抄的话弓会一直拉着、松手满蓄力。
 * 后两处只在这一 tick 事件改过剩余时间时才按 Forge 走，原版流程（包括使用时长为 0 的物品）不受影响。
 * </p>
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityUseItemMixin {

    @Shadow
    protected int useItemRemaining;

    @Shadow
    protected abstract void completeUsingItem();

    // HEAD 先于原版的判空、判「已经在用」，Forge 是判过才发，这里自己补上
    @Inject(method = "startUsingItem", at = @At("HEAD"), cancellable = true)
    private void kuvalich$useItemStart(InteractionHand hand, CallbackInfo ci,
                                       @Share("kuvalich$startDuration") LocalIntRef duration,
                                       @Share("kuvalich$startPosted") LocalBooleanRef posted) {
        LivingEntity self = (LivingEntity) (Object) this;
        ItemStack stack = self.getItemInHand(hand);
        if (stack.isEmpty() || self.isUsingItem()) {
            return;
        }
        int vanilla = stack.getUseDuration(self);
        LivingEntityUseItemEvent.Start event = KuvaBus.post(new LivingEntityUseItemEvent.Start(self, stack, vanilla));
        // 监听改成不到 1 的也不开始（Forge 的默认配置）；没改的照原版，时长为 0 的物品原版照样能用
        if (event.isCanceled() || event.getDuration() != vanilla && event.getDuration() <= 0) {
            ci.cancel();
            return;
        }
        duration.set(event.getDuration());
        posted.set(true);
    }

    // startUsingItem 里只有这一次 getUseDuration（偏移 29），结果直接写进 useItemRemaining
    @ModifyExpressionValue(method = "startUsingItem",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getUseDuration(Lnet/minecraft/world/entity/LivingEntity;)I"))
    private int kuvalich$useItemStartDuration(int vanilla,
                                              @Share("kuvalich$startDuration") LocalIntRef duration,
                                              @Share("kuvalich$startPosted") LocalBooleanRef posted) {
        return posted.get() ? duration.get() : vanilla;
    }

    @Inject(method = "updateUsingItem", at = @At("HEAD"))
    private void kuvalich$useItemTick(ItemStack stack, CallbackInfo ci,
                                      @Share("kuvalich$tickChanged") LocalBooleanRef changed) {
        if (stack.isEmpty()) {
            return;
        }
        int remaining = useItemRemaining;
        LivingEntityUseItemEvent.Tick event = KuvaBus.post(
                new LivingEntityUseItemEvent.Tick((LivingEntity) (Object) this, stack, remaining));
        int result = event.isCanceled() ? -1 : event.getDuration();
        if (result != remaining) {
            useItemRemaining = result;
            changed.set(true);
        }
    }

    // updateUsingItem 里只有这一次 onUseTick（偏移 10）
    @WrapWithCondition(method = "updateUsingItem",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;onUseTick(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;I)V"))
    private boolean kuvalich$skipUseTick(ItemStack stack, Level level, LivingEntity user, int remaining,
                                         @Share("kuvalich$tickChanged") LocalBooleanRef changed) {
        return !changed.get() || remaining > 0;
    }

    // 剩余时间减一写回之后（偏移 34，方法里唯一一次写这个字段）。原版接着判是否恰好为 0，小于 0 的这里按 Forge 结束
    @Inject(method = "updateUsingItem",
            at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/LivingEntity;useItemRemaining:I",
                    opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void kuvalich$finishAfterTickEvent(ItemStack stack, CallbackInfo ci,
                                               @Share("kuvalich$tickChanged") LocalBooleanRef changed) {
        if (changed.get() && useItemRemaining < 0
                && !((LivingEntity) (Object) this).level().isClientSide && !stack.useOnRelease()) {
            completeUsingItem();
        }
    }
}
