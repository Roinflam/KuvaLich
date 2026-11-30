package pers.roinflam.kuvalich.mixin;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.network.datasync.EntityDataManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 实体同步数据的全部条目，找别的模组存血量的字段时要逐个看。Mojmap 名，由 Mixin 重映射
 */
@Mixin(EntityDataManager.class)
public interface SynchedEntityDataAccessor {

    @Accessor("itemsById")
    Int2ObjectMap<EntityDataManager.DataItem<?>> kuvalich$getItemsById();
}
