package pers.roinflam.kuvalich.forge.platform;

import net.minecraft.entity.ai.attributes.IAttribute;
import net.minecraftforge.common.ForgeMod;
import pers.roinflam.kuvalich.platform.PlatformAttributes;

public final class ForgeAttributes implements PlatformAttributes {

    @Override
    public IAttribute entityReach() {
        return ForgeMod.ENTITY_REACH.get();
    }

    @Override
    public IAttribute blockReach() {
        return ForgeMod.BLOCK_REACH.get();
    }
}
