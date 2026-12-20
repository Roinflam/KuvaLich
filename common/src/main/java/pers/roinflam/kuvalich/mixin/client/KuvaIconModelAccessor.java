package pers.roinflam.kuvalich.mixin.client;

import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

// 原版 ModelManager 的公开取模型方法只接受带变体的 ID。bakedRegistry 是原版字段，由 Loom 重映射。
@Mixin(ModelManager.class)
public interface KuvaIconModelAccessor {
    @Accessor("bakedRegistry")
    Map<ResourceLocation, BakedModel> kuvalich$iconModels();
}
