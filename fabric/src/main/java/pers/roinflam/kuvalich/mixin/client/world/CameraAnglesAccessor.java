package pers.roinflam.kuvalich.mixin.client.world;

import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// 只改角度、不动朝向向量，对应 Forge 补的 Camera#setAnglesInternal
@Mixin(Camera.class)
public interface CameraAnglesAccessor {

    @Accessor("xRot")
    void kuvalich$setXRot(float xRot);

    @Accessor("yRot")
    void kuvalich$setYRot(float yRot);
}
