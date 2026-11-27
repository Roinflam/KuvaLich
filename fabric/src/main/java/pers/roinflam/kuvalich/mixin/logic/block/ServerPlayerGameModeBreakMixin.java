package pers.roinflam.kuvalich.mixin.logic.block;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import pers.roinflam.kuvalich.fabric.event.logic.BlockBreakEvents;

/**
 * 给挖掘事件记下一次 {@code destroyBlock} 的经过：方法进出（@WrapMethod 包住整个方法体，含 Fabric API 发 BEFORE 的那段，
 * 抛异常也一定出栈）、方块到底拆没拆掉（原版只有这一处 {@code removeBlock}）。Forge 在方法末尾放经验，这里在原方法返回之后放。
 */
@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeBreakMixin {

    @Shadow
    protected ServerLevel level;

    @Shadow
    public abstract boolean isCreative();

    @WrapMethod(method = "destroyBlock")
    private boolean kuvalich$breakFrame(BlockPos pos, Operation<Boolean> original) {
        BlockBreakEvents.Frame frame = BlockBreakEvents.enter(level, pos);
        boolean result;
        try {
            result = original.call(pos);
        } finally {
            BlockBreakEvents.exit(frame);
        }
        BlockBreakEvents.afterBreak(frame, isCreative());
        return result;
    }

    @WrapOperation(method = "destroyBlock",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerLevel;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
    private boolean kuvalich$recordRemoved(ServerLevel instance, BlockPos pos, boolean isMoving,
                                           Operation<Boolean> original) {
        boolean removed = original.call(instance, pos, isMoving);
        BlockBreakEvents.blockRemoved(instance, pos, removed);
        return removed;
    }
}
