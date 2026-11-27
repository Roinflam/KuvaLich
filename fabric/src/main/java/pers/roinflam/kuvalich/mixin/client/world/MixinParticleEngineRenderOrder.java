package pers.roinflam.kuvalich.mixin.client.world;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleRenderType;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import pers.roinflam.kuvalich.client.fx.KuvaParticleRenderTypes;

import java.util.ArrayList;
import java.util.List;

/**
 * 原版粒子引擎只画写死在 {@code RENDER_ORDER} 里的渲染类型，Forge 改成画全部类型、自定义的排在原版之后。
 * 这里在 {@code render} 读那张表的地方换成「原版表 + 本模组两种」，柔光在前、加法在后：
 * 暗的雾先画，亮的光叠在上面，和 Forge 上靠身份哈希排出来的先后一样。
 * {@code require = 0}：光影模组改写这一处时自定义粒子不画，但不影响启动。优先级高于 1000 的原因同世界渲染阶段那个 mixin：
 * 别的模组用默认优先级整个换掉这个方法时，同级的注入不看 {@code require} 直接报错。
 */
@Mixin(value = ParticleEngine.class, priority = 1500)
public abstract class MixinParticleEngineRenderOrder {

    @Unique
    private static List<ParticleRenderType> kuvalich$source;
    @Unique
    private static List<ParticleRenderType> kuvalich$withCustom;

    @ModifyExpressionValue(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;Lnet/minecraft/client/renderer/LightTexture;Lnet/minecraft/client/Camera;F)V",
            at = @At(value = "FIELD",
                    target = "Lnet/minecraft/client/particle/ParticleEngine;RENDER_ORDER:Ljava/util/List;",
                    opcode = Opcodes.GETSTATIC),
            require = 0)
    private List<ParticleRenderType> kuvalich$appendCustomTypes(List<ParticleRenderType> original) {
        if (original != kuvalich$source) {
            List<ParticleRenderType> list = new ArrayList<>(original.size() + 2);
            list.addAll(original);
            list.add(KuvaParticleRenderTypes.SOFT);
            list.add(KuvaParticleRenderTypes.ADDITIVE);
            kuvalich$withCustom = List.copyOf(list);
            kuvalich$source = original;
        }
        return kuvalich$withCustom;
    }
}
