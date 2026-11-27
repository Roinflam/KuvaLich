package pers.roinflam.kuvalich.mixin.logic.combat;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.ArrowLooseEvent;

/**
 * 松弓事件。Forge 在找完弹药、判「没弹药就返回」之前发，取消或蓄力改成负数就不射，否则返回值当蓄力用。
 */
@Mixin(BowItem.class)
public abstract class BowItemArrowLooseMixin {

    /*
     * releaseUsing 里第一次 ItemStack.isEmpty（偏移 52）是判弹药那句，这时槽 6 是无限 / 创造、槽 7 是找到的弹药。
     * 蓄力（槽 8）原版要到偏移 92 才算，这里按同一个式子先算出来发事件，结果在下面存槽 8 时换进去。
     */
    @Inject(method = "releaseUsing",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isEmpty()Z", ordinal = 0),
            cancellable = true)
    private void kuvalich$arrowLoose(ItemStack bow, Level level, LivingEntity user, int timeLeft, CallbackInfo ci,
                                     @Local(index = 6) boolean infinite, @Local(index = 7) ItemStack projectile,
                                     @Share("kuvalich$charge") LocalIntRef charge,
                                     @Share("kuvalich$chargePosted") LocalBooleanRef posted) {
        int vanilla = ((BowItem) (Object) this).getUseDuration(bow) - timeLeft;
        ArrowLooseEvent event = KuvaBus.post(new ArrowLooseEvent((Player) user, bow, level, vanilla,
                !projectile.isEmpty() || infinite));
        if (event.isCanceled() || event.getCharge() < 0) {
            ci.cancel();
            return;
        }
        charge.set(event.getCharge());
        posted.set(true);
    }

    // 槽 8 只在偏移 92 存这一次
    @ModifyVariable(method = "releaseUsing", at = @At("STORE"), index = 8)
    private int kuvalich$arrowLooseCharge(int vanilla,
                                          @Share("kuvalich$charge") LocalIntRef charge,
                                          @Share("kuvalich$chargePosted") LocalBooleanRef posted) {
        return posted.get() ? charge.get() : vanilla;
    }
}
