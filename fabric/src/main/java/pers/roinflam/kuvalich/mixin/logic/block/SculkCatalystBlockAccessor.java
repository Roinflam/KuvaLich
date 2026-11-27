package pers.roinflam.kuvalich.mixin.logic.block;

import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.block.SculkCatalystBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SculkCatalystBlock.class)
public interface SculkCatalystBlockAccessor {

    @Accessor("xpRange")
    IntProvider kuvalich$xpRange();
}
