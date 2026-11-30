package pers.roinflam.kuvalich.forge.platform;

import net.minecraft.entity.ai.attributes.IAttribute;
import net.minecraft.entity.player.EntityPlayer;
import pers.roinflam.kuvalich.mc112.attr.AttributeRegistry;
import pers.roinflam.kuvalich.platform.PlatformAttributes;

// 1.12.2 的 Forge 只有方块距离（挂在 EntityPlayer 上），攻击距离是本模组自己登记的
public final class ForgeAttributes implements PlatformAttributes {

    @Override
    public IAttribute entityReach() {
        return AttributeRegistry.ENTITY_REACH;
    }

    @Override
    public IAttribute blockReach() {
        return EntityPlayer.REACH_DISTANCE;
    }
}
