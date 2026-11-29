package pers.roinflam.kuvalich.mixin.logic.combat;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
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
 * 松弓事件，位置同 NeoForge：判过「没弹药就返回」、算出蓄力之后发，取消或蓄力改成负数就不射，否则返回值当蓄力用。
 * 「有弹药」和 NeoForge 一样恒为 true：没弹药的已经返回了（创造模式由 getProjectile 补一支箭）。
 */
@Mixin(BowItem.class)
public abstract class BowItemArrowLooseMixin {

    // releaseUsing 里槽 7（蓄力 = 使用时长 - 剩余时间）只在偏移 40 存这一次，存之前发事件、换成事件里的数
    @ModifyVariable(method = "releaseUsing", at = @At("STORE"), index = 7)
    private int kuvalich$arrowLoose(int vanilla, ItemStack bow, Level level, LivingEntity user, int timeLeft,
                                    @Share("kuvalich$looseCanceled") LocalBooleanRef canceled) {
        ArrowLooseEvent event = KuvaBus.post(new ArrowLooseEvent((Player) user, bow, level, vanilla, true));
        if (event.isCanceled() || event.getCharge() < 0) {
            canceled.set(true);
            return vanilla;
        }
        return event.getCharge();
    }

    // 紧接着就是 getPowerForTime(蓄力)（偏移 44），取消就在这里返回，后面的拉弓、射箭都不走
    @Inject(method = "releaseUsing",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/BowItem;getPowerForTime(I)F"),
            cancellable = true)
    private void kuvalich$arrowLooseCanceled(ItemStack bow, Level level, LivingEntity user, int timeLeft,
                                             CallbackInfo ci,
                                             @Share("kuvalich$looseCanceled") LocalBooleanRef canceled) {
        if (canceled.get()) {
            ci.cancel();
        }
    }
}
