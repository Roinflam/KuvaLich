package pers.roinflam.kuvalich.mixin.logic.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.fabric.event.logic.BlockExperienceEvents;

/**
 * 拆方块时这一格自己放的经验先收下，等经验事件发完再按事件里的数放（见 {@link BlockExperienceEvents}）。
 * 只收正在拆的那一格、只在 {@code dropResources} 期间，别的时候照常放。
 */
@Mixin(Block.class)
public abstract class BlockPopExperienceMixin {

    @Inject(method = "popExperience", at = @At("HEAD"), cancellable = true)
    private void kuvalich$captureForEvent(ServerLevel level, BlockPos pos, int amount, CallbackInfo ci) {
        if (BlockExperienceEvents.capture(level, pos, amount)) {
            ci.cancel();
        }
    }
}
