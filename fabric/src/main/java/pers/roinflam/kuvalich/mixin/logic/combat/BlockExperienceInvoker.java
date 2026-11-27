package pers.roinflam.kuvalich.mixin.logic.combat;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Block.class)
public interface BlockExperienceInvoker {

    @Invoker("popExperience")
    void kuvalich$popExperience(ServerLevel level, BlockPos pos, int amount);
}
