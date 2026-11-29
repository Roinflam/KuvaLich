package pers.roinflam.kuvalich.mixin.logic.reach;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 交互距离 1.21.1 原版自带属性，别的判定都已经读它，只剩横扫这一处还是写死的。
 */
@Mixin(Player.class)
public abstract class PlayerReachMixin {

    /*
     * 横扫打到旁边的怪要求距离平方 < 9.0，attack 里只有这一个 9.0（偏移 742）。NeoForge 换成实体交互距离的平方，
     * 这里把属性比默认值多出来的部分加到传进来的上限上，默认属性下结果相同，别的模组在同一处改过的照样保留。
     * 开光武器那边另有一处把距离判定整个去掉，不冲突。
     */
    @ModifyExpressionValue(method = "attack", at = @At(value = "CONSTANT", args = "doubleValue=9.0"))
    private double kuvalich$sweepReach(double limitSquared) {
        double extra = ((Player) (Object) this).entityInteractionRange()
                - Attributes.ENTITY_INTERACTION_RANGE.value().getDefaultValue();
        double limit = Math.max(0.0, Math.sqrt(limitSquared) + extra);
        return limit * limit;
    }
}
