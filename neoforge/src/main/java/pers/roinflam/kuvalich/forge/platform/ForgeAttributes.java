package pers.roinflam.kuvalich.forge.platform;

import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraftforge.common.ForgeMod;
import pers.roinflam.kuvalich.platform.PlatformAttributes;

public final class ForgeAttributes implements PlatformAttributes {

    @Override
    public Attribute entityReach() {
        return ForgeMod.ENTITY_REACH.get();
    }

    @Override
    public Attribute blockReach() {
        return ForgeMod.BLOCK_REACH.get();
    }
}
