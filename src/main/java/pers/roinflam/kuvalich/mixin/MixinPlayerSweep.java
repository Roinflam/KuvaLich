package pers.roinflam.kuvalich.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.AxisAlignedBB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pers.roinflam.kuvalich.forge.MixinProbe;
import pers.roinflam.kuvalich.mc112.attr.AttributeRegistry;
import pers.roinflam.kuvalich.module.weapon.WeaponModuleHandler;

/**
 * 横扫之刃搜索范围Mixin
 *
 * 仅当主手武器拥有赤毒武器模组系统（hasBase）时生效，不影响原版逻辑。
 *
 * 两处修改（仅对模组武器生效）：
 * 1. 搜索范围：按未减半的攻击距离比例扩大目标碰撞箱外扩出来的搜索框
 * 2. 距离限制：取消 getDistanceSq < 9.0 的检查
 *
 * 无模组武器时两处均返回原版默认值，行为完全不变。
 * 1.12.2：搜索框是方法里唯一一次 grow(1.0, 0.25, 1.0)，距离是唯一一次 getDistanceSq(Entity)；
 * 原版只有拿剑（ItemSword）才横扫。用 WrapOperation 而不是 Redirect，别的模组改同一处时能叠着生效。
 */
@Mixin(EntityPlayer.class)
public abstract class MixinPlayerSweep {

    /**
     * 包住横扫搜索框的外扩
     * 仅对模组武器生效：按未减半的攻击距离比例扩大搜索范围 X/Z 轴
     * 非模组武器：返回原版默认搜索范围
     *
     * 推导：
     *   减半后实际 ENTITY_REACH = 3.0 × (1 + attackRange × 0.5)
     *   ratio = actualReach / 3.0
     *   未减半 fullRatio = 2 × ratio - 1
     *
     * 举例（attackRange=1.1）：
     *   实际 reach = 4.65格，ratio = 1.55
     *   fullRatio = 2 × 1.55 - 1 = 2.1
     *   搜索范围等效 inflate(2.1, 0.25, 2.1)
     */
    @WrapOperation(
            method = "attackTargetEntityWithCurrentItem",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/util/math/AxisAlignedBB;grow(DDD)Lnet/minecraft/util/math/AxisAlignedBB;"
            )
    )
    private AxisAlignedBB kuvalich$scaleSweepHitBox(AxisAlignedBB box, double x, double y, double z,
                                                    Operation<AxisAlignedBB> op) {
        if (MixinProbe.ENABLED) {
            MixinProbe.hit("MixinPlayerSweep.scaleSweepHitBox");
        }
        AxisAlignedBB original = op.call(box, x, y, z);
        EntityPlayer player = (EntityPlayer) (Object) this;

        // 非模组武器，走原版逻辑
        ItemStack weapon = player.getHeldItemMainhand();
        if (weapon.isEmpty() || !WeaponModuleHandler.hasBase(weapon)) {
            return original;
        }

        IAttributeInstance attr = player.getEntityAttribute(AttributeRegistry.ENTITY_REACH);
        double reach = attr == null ? 3.0 : attr.getAttributeValue();
        double ratio = reach / 3.0;

        // 还原为未减半的完整比例
        double fullRatio = 2.0 * ratio - 1.0;

        // 没有额外攻击距离时不扩大
        if (fullRatio <= 1.0) {
            return original;
        }

        double extraInflate = fullRatio - 1.0;
        return original.grow(extraInflate, 0, extraInflate);
    }

    /**
     * 取消横扫的距离限制（仅对模组武器生效）
     * 非模组武器返回真实距离，保持原版行为
     *
     * 横扫的实际范围完全由上面的搜索框控制。
     */
    @WrapOperation(
            method = "attackTargetEntityWithCurrentItem",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/entity/player/EntityPlayer;getDistanceSq(Lnet/minecraft/entity/Entity;)D"
            )
    )
    private double kuvalich$removeSweepDistanceCheck(EntityPlayer self, Entity other, Operation<Double> op) {
        if (MixinProbe.ENABLED) {
            MixinProbe.hit("MixinPlayerSweep.removeSweepDistanceCheck");
        }
        ItemStack weapon = self.getHeldItemMainhand();
        if (weapon.isEmpty() || !WeaponModuleHandler.hasBase(weapon)) {
            return op.call(self, other);
        }
        return 0.0;
    }
}
