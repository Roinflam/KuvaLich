package pers.roinflam.kuvalich.mixin.client.platform;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pers.roinflam.kuvalich.fabric.client.FabricClientPlatform;

import java.util.Map;

/**
 * 原版一个键只认表里最后放进去的那个按键。处决键默认 X，放进表里就把原版「加载快捷栏」顶掉了；
 * 它改成每 tick 读物理按键，不需要在表里。注在 {@code resetMapping} 循环里唯一那次 {@code Map.put}。
 */
@Mixin(KeyMapping.class)
public abstract class MixinKeyMappingReset {

    @WrapOperation(method = "resetMapping",
            at = @At(value = "INVOKE", target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object kuvalich$skipPhysical(Map<Object, Object> map, Object key, Object value,
                                                Operation<Object> original) {
        if (value instanceof KeyMapping mapping && FabricClientPlatform.pollsPhysical(mapping)) {
            return null;
        }
        return original.call(map, key, value);
    }
}
