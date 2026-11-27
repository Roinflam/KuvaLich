package pers.roinflam.kuvalich.mixin.logic.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.fabric.event.logic.BlockBreakEvents;

/**
 * 玩家挖认得的方块时，这一格原版自己放的经验拦掉，破坏完改按挖掘事件里的数放（见 {@link BlockBreakEvents}）。
 * 只拦正在挖的那一格、只在 {@code destroyBlock} 期间，别的来源（爆炸、别的模组拆方块）照常。
 */
@Mixin(Block.class)
public abstract class BlockPopExperienceMixin {

    @Inject(method = "popExperience", at = @At("HEAD"), cancellable = true)
    private void kuvalich$replacedByBreakEvent(ServerLevel level, BlockPos pos, int amount, CallbackInfo ci) {
        if (BlockBreakEvents.suppressVanillaExperience(level, pos)) {
            ci.cancel();
        }
    }
}
