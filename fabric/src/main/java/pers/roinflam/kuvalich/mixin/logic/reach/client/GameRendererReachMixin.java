package pers.roinflam.kuvalich.mixin.logic.reach.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import pers.roinflam.kuvalich.fabric.platform.FabricAttributes;

/**
 * 准星选取照 Forge 打过补丁的 GameRenderer#pick 改：方块和实体都按两种交互距离里较大的那个去找，
 * 找到的方块超出方块距离当没找到，实体超出实体距离当没找到。默认属性下和原版一样（生存 4.5 / 3，创造 5 / 6）。
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererReachMixin {

    @Shadow
    @Final
    Minecraft minecraft;

    // pick 里唯一一次 getPickRange，后面的方块射线、实体搜索范围都从这个局部变量来
    @ModifyExpressionValue(method = "pick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;getPickRange()F"))
    private float kuvalich$pickWithLongerReach(float blockRange) {
        LocalPlayer player = minecraft.player;
        return player == null ? blockRange : Math.max(blockRange, (float) FabricAttributes.entityReach(player));
    }

    // 范围放大到实体距离之后，射线可能打到方块距离以外的方块，Forge 把这种当未命中（实体也不能隔着它选中）
    @WrapOperation(method = "pick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;pick(DFZ)Lnet/minecraft/world/phys/HitResult;"))
    private HitResult kuvalich$dropOutOfReachBlock(Entity camera, double range, float partialTick, boolean fluids,
                                                   Operation<HitResult> original) {
        HitResult hit = original.call(camera, range, partialTick, fluids);
        if (hit == null || hit.getType() == HitResult.Type.MISS || minecraft.gameMode == null) {
            return hit;
        }
        double blockRange = minecraft.gameMode.getPickRange();
        if (range <= blockRange) {
            return hit;
        }
        Vec3 location = hit.getLocation();
        if (location.distanceToSqr(camera.getEyePosition(partialTick)) <= blockRange * blockRange) {
            return hit;
        }
        Vec3 look = camera.getViewVector(1.0F);
        return BlockHitResult.miss(location, Direction.getNearest(look.x, look.y, look.z), BlockPos.containing(location));
    }

    // 创造模式原版走另一支，实体距离写死 6、不截断；Forge 关掉这一支，创造的 6 格由实体距离的 +3 给
    @ModifyExpressionValue(method = "pick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;hasFarPickRange()Z"))
    private boolean kuvalich$noFarPickBranch(boolean farPickRange) {
        return minecraft.player == null && farPickRange;
    }

    // 实体命中距离平方和 9.0（生存 3 格）比，超了当未命中；换成实体距离
    @ModifyExpressionValue(method = "pick", at = @At(value = "CONSTANT", args = "doubleValue=9.0"))
    private double kuvalich$entityReachCutoff(double cutoffSquared) {
        LocalPlayer player = minecraft.player;
        if (player == null) {
            return cutoffSquared;
        }
        double cutoff = Math.max(0.0, Math.sqrt(cutoffSquared) + FabricAttributes.entityReach(player) - FabricAttributes.ENTITY_REACH_BASE);
        return cutoff * cutoff;
    }
}
