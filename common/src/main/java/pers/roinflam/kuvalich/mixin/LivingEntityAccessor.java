package pers.roinflam.kuvalich.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * {@code LivingEntity} 上用到的私有成员（跳跃冷却、物品使用剩余时间、每 tick 的物品使用更新）。
 * 以前按 SRG 名反射，换个加载器名字就对不上。Mojmap 名，由 Mixin 重映射
 */
@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {

    @Accessor("noJumpDelay")
    void kuvalich$setNoJumpDelay(int ticks);

    @Accessor("useItemRemaining")
    int kuvalich$getUseItemRemaining();

    @Accessor("useItemRemaining")
    void kuvalich$setUseItemRemaining(int ticks);

    @Accessor("lastHurt")
    float kuvalich$getLastHurt();

    @Invoker("updatingUsingItem")
    void kuvalich$updatingUsingItem();
}
