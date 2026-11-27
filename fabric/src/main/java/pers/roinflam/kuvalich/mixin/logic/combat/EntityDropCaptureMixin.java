package pers.roinflam.kuvalich.mixin.logic.combat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import pers.roinflam.kuvalich.fabric.combat.DropCaptureHolder;

import java.util.List;

/**
 * 掉落收集的列表挂在实体自己身上，同 Forge 的 {@code captureDrops}：只收这个实体自己 {@code spawnAtLocation} 出的，
 * 收集期间别的实体掉东西各走各的。开关由 {@link LivingEntityDropsMixin} 管。
 */
@Mixin(Entity.class)
public abstract class EntityDropCaptureMixin implements DropCaptureHolder {

    @Unique
    @Nullable
    private List<ItemEntity> kuvalich$capturedDrops;

    @Override
    @Nullable
    public List<ItemEntity> kuvalich$getCapturedDrops() {
        return kuvalich$capturedDrops;
    }

    @Override
    public void kuvalich$setCapturedDrops(@Nullable List<ItemEntity> drops) {
        kuvalich$capturedDrops = drops;
    }

    // spawnAtLocation(ItemStack, float) 里只有这一处 addFreshEntity（偏移 58），Forge 在同一处改成进列表
    @WrapOperation(method = "spawnAtLocation(Lnet/minecraft/world/item/ItemStack;F)Lnet/minecraft/world/entity/item/ItemEntity;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean kuvalich$captureDrop(Level level, Entity entity, Operation<Boolean> original) {
        List<ItemEntity> drops = kuvalich$capturedDrops;
        if (drops != null && entity instanceof ItemEntity item) {
            drops.add(item);
            return true;
        }
        return original.call(level, entity);
    }
}
