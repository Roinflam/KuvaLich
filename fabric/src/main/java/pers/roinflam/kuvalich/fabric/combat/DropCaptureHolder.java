package pers.roinflam.kuvalich.fabric.combat;

import net.minecraft.world.entity.item.ItemEntity;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 实体身上的掉落收集列表，同 Forge 的 {@code Entity#captureDrops}。不为 null 时这个实体
 * {@code spawnAtLocation} 出的掉落物进列表、不进世界。
 * <p>
 * 由 {@code Entity} 上的 mixin 实现；放在 mixin 包外面，因为 mixin 包里的类不能被直接引用。
 * </p>
 */
public interface DropCaptureHolder {

    @Nullable
    List<ItemEntity> kuvalich$getCapturedDrops();

    void kuvalich$setCapturedDrops(@Nullable List<ItemEntity> drops);
}
