package pers.roinflam.kuvalich.mixin.client.platform;

import net.minecraft.client.model.PlayerModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// Fabric 加渲染层的回调不带皮肤名，宽臂细臂只能从模型上取
@Mixin(PlayerModel.class)
public interface PlayerModelAccessor {

    @Accessor("slim")
    boolean kuvalich$slim();
}
