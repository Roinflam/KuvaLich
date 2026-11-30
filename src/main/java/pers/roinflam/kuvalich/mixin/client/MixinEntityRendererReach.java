package pers.roinflam.kuvalich.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import pers.roinflam.kuvalich.forge.MixinProbe;
import pers.roinflam.kuvalich.mc112.attr.AttributeRegistry;

/**
 * 客户端准星选实体时用玩家的实体交互距离，替掉 {@code getMouseOver} 里写死的两个 3.0
 * （一个判「方块距离比 3 远时要不要截实体」，一个是截断距离本身）。
 * 目标是原版方法，写 MCP 名、不带 remap = false，由 refmap 换成 SRG。
 * <p>
 * 放在可以落空的那份配置里：OptiFine 之类改了这个方法时注入不上，退回原版的 3 格，只是远距离的武器在客户端点不中，
 * 服务端那一侧照常放行。实体距离超过方块距离（生存 4.5）时仍按方块距离截，原版就是在这个范围里找实体的。
 * </p>
 */
@Mixin(EntityRenderer.class)
public abstract class MixinEntityRendererReach {

    @ModifyConstant(method = "getMouseOver", constant = @Constant(doubleValue = 3.0D), require = 0)
    private double kuvalich$entityReach(double vanilla) {
        if (MixinProbe.ENABLED) {
            MixinProbe.hit("MixinEntityRendererReach.entityReach");
        }
        EntityPlayer player = Minecraft.getMinecraft().player;
        if (player == null) {
            return vanilla;
        }
        IAttributeInstance reach = player.getEntityAttribute(AttributeRegistry.ENTITY_REACH);
        return reach != null ? reach.getAttributeValue() : vanilla;
    }
}
