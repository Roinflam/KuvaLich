package pers.roinflam.kuvalich.mixin;

import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import pers.roinflam.kuvalich.forge.MixinProbe;
import pers.roinflam.kuvalich.mc112.attr.AttributeRegistry;

/**
 * 服务端认玩家打 / 点实体的距离按实体攻击距离属性算（1.20.1 是 Forge 自带的属性，1.12.2 写死 6 格、看不见时 3 格）。
 * 属性默认 3，算出来正好是原版的 36 和 9。挂不上时退回原版距离，加了攻击距离的武器在服务端打不到远处的目标。
 */
@Mixin(NetHandlerPlayServer.class)
public abstract class MixinServerEntityReach {

    @ModifyConstant(method = "processUseEntity", constant = @Constant(doubleValue = 36.0D))
    private double kuvalich$visibleReach(double vanilla) {
        if (MixinProbe.ENABLED) {
            MixinProbe.hit("MixinServerEntityReach.visibleReach");
        }
        double reach = kuvalich$reach();
        return reach < 0 ? vanilla : (reach + 3.0) * (reach + 3.0);
    }

    @ModifyConstant(method = "processUseEntity", constant = @Constant(doubleValue = 9.0D))
    private double kuvalich$hiddenReach(double vanilla) {
        if (MixinProbe.ENABLED) {
            MixinProbe.hit("MixinServerEntityReach.hiddenReach");
        }
        double reach = kuvalich$reach();
        return reach < 0 ? vanilla : reach * reach;
    }

    // 取不到属性时返回 -1，由调用方用原版值
    private double kuvalich$reach() {
        EntityPlayerMP player = ((NetHandlerPlayServer) (Object) this).player;
        if (player == null) {
            return -1;
        }
        IAttributeInstance attr = player.getEntityAttribute(AttributeRegistry.ENTITY_REACH);
        return attr == null ? -1 : attr.getAttributeValue();
    }
}
