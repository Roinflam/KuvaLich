package pers.roinflam.kuvalich.mixin.logic.combat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.AttackEntityEvent;
import pers.roinflam.kuvalich.module.weapon.WeaponCombatHandler;
import pers.roinflam.kuvalich.module.weapon.WeaponModuleHandler;
import pers.roinflam.kuvalich.platform.Services;

/*
 * 攻击蓄力重置挪后的写法改写自 CarianStyle（Roinflam，CC BY-NC-SA 4.0）的 FabricPlayerDamageMixin。
 */

/**
 * {@code Player.attack} 上的几件事：原版挥击的层数、攻击事件、蓄力重置挪到返回时、开光武器的横扫范围。
 * 层数和攻击事件必须在同一个 HEAD 处理器里，先加层数再发事件（攻击事件里的武器要读到这一击的蓄力）。
 * 不用 Fabric API 的 {@code AttackEntityCallback}：它在 {@code ServerPlayer.attack} 开头发，那时层数还没加。
 */
@Mixin(Player.class)
public abstract class PlayerAttackMixin {

    @Unique
    private int kuvalich$owedResets;

    // Forge 的攻击事件在 isAttackable 之前（attack 偏移 2）
    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void kuvalich$attackEntity(Entity target, CallbackInfo ci) {
        WeaponCombatHandler.beginVanillaAttack();
        if (KuvaBus.post(new AttackEntityEvent((Player) (Object) this, target)).isCanceled()) {
            // ci.cancel() 不经过下面的 RETURN，层数在这里退
            WeaponCombatHandler.endVanillaAttack();
            ci.cancel();
        }
    }

    /*
     * 原版在 hurt 之前就清蓄力（偏移 100，全方法唯一一次），整条伤害事件链读到的都是清过的；Forge 挪到了方法最后。
     * 这里先不清，记下这次该清（存原操作，别的模组对这次调用的包装照样执行），返回时补上。
     * 开头两处返回（目标不可攻击、skipAttackInteraction）在这一句之前，原版和 Forge 都不清，这里也不清；
     * 所以不能在每个 RETURN 都清，打不可攻击的实体会把蓄力清掉。
     * 打回弹射物那处返回（偏移 170）在这一句之后，这里照原版清；NeoForge 把清蓄力挪进了后面的分支，那一下不清。
     *
     * 别的模组在 hurt 之后 ci.cancel() 掉 attack 或中途抛异常时走不到 RETURN，蓄力就一直不清（能连点满伤害），
     * 所以另记一笔欠账，下一次玩家 tick 开头还欠着就直接清。按次数记，嵌套出手内层只销自己那笔。
     */
    @WrapOperation(method = "attack",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;resetAttackStrengthTicker()V"))
    private void kuvalich$deferAttackStrengthReset(Player self, Operation<Void> original,
                                                   @Share("kuvalich$deferredReset") LocalRef<Operation<Void>> deferred) {
        deferred.set(original);
        kuvalich$owedResets++;
    }

    // 先清蓄力再退层数，和 Forge 上方法末尾清、MixinPlayerAttackStrength 在 RETURN 退层数的先后一样
    @Inject(method = "attack", at = @At("RETURN"))
    private void kuvalich$finishAttack(Entity target, CallbackInfo ci,
                                       @Share("kuvalich$deferredReset") LocalRef<Operation<Void>> deferred) {
        try {
            Operation<Void> reset = deferred.get();
            if (reset != null) {
                deferred.set(null);
                if (kuvalich$owedResets > 0) {
                    kuvalich$owedResets--;
                }
                reset.call((Player) (Object) this);
            }
        } finally {
            WeaponCombatHandler.endVanillaAttack();
        }
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void kuvalich$settleOwedReset(CallbackInfo ci) {
        if (kuvalich$owedResets > 0) {
            kuvalich$owedResets = 0;
            ((Player) (Object) this).resetAttackStrengthTicker();
        }
    }

    /*
     * 横扫：Forge 版的 MixinPlayerSweep 改的是 Forge 加的 getSweepHitBox 和按交互距离比的那处距离，Fabric 上没有，
     * 改原版对应的两处。attack 里只有一处 AABB.inflate（偏移 651，目标碰撞箱 inflate(1, 0.25, 1)）
     * 和一处 distanceToSqr（偏移 739，和 9.0 比）。只动开光武器，算法照 Forge 版。
     * 原版横扫要求 instanceof SwordItem，Forge 是 canPerformAction(SWORD_SWEEP)；本模组武器都继承 SwordItem，不受影响。
     */
    @WrapOperation(method = "attack",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/AABB;inflate(DDD)Lnet/minecraft/world/phys/AABB;"))
    private AABB kuvalich$scaleSweepHitBox(AABB box, double x, double y, double z, Operation<AABB> original) {
        AABB vanilla = original.call(box, x, y, z);
        Player self = (Player) (Object) this;
        if (!kuvalich$hasModdedWeapon(self)) {
            return vanilla;
        }
        Holder<Attribute> entityReach = Services.attributes().entityReach();
        AttributeInstance reach = entityReach == null ? null : self.getAttribute(entityReach);
        if (reach == null) {
            return vanilla;
        }
        // 交互距离是减半后的 3.0 × (1 + 攻击距离 × 0.5)，横扫按没减半的比例放大
        double fullRatio = 2.0 * (reach.getValue() / 3.0) - 1.0;
        if (fullRatio <= 1.0) {
            return vanilla;
        }
        double extra = fullRatio - 1.0;
        return vanilla.inflate(extra, 0, extra);
    }

    @WrapOperation(method = "attack",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;distanceToSqr(Lnet/minecraft/world/entity/Entity;)D"))
    private double kuvalich$removeSweepDistanceCheck(Player self, Entity other, Operation<Double> original) {
        return kuvalich$hasModdedWeapon(self) ? 0.0 : original.call(self, other);
    }

    @Unique
    private static boolean kuvalich$hasModdedWeapon(Player player) {
        ItemStack weapon = player.getMainHandItem();
        return !weapon.isEmpty() && WeaponModuleHandler.hasBase(weapon);
    }
}
