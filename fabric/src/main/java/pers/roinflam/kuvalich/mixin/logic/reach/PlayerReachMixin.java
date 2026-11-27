package pers.roinflam.kuvalich.mixin.logic.reach;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pers.roinflam.kuvalich.fabric.platform.FabricAttributes;

@Mixin(Player.class)
public abstract class PlayerReachMixin {

    // 和 Forge 一样挂在玩家的默认属性表上（Forge 在 createAttributes 末尾 add 这两个）
    @ModifyReturnValue(method = "createAttributes", at = @At("RETURN"))
    private static AttributeSupplier.Builder kuvalich$addReach(AttributeSupplier.Builder builder) {
        return builder.add(FabricAttributes.ENTITY_REACH).add(FabricAttributes.BLOCK_REACH);
    }

    /*
     * 横扫打到旁边的怪要求距离平方 < 9.0，attack 里只有这一个 9.0。Forge 换成实体交互距离的平方（不带创造加成），
     * 拿什么武器都一样；开光武器那边另有一处把距离判定整个去掉，不冲突。
     */
    @ModifyExpressionValue(method = "attack", at = @At(value = "CONSTANT", args = "doubleValue=9.0"))
    private double kuvalich$sweepReach(double limitSquared) {
        double extra = FabricAttributes.rawValue((Player) (Object) this, FabricAttributes.ENTITY_REACH)
                - FabricAttributes.ENTITY_REACH_BASE;
        double limit = Math.max(0.0, Math.sqrt(limitSquared) + extra);
        return limit * limit;
    }
}
