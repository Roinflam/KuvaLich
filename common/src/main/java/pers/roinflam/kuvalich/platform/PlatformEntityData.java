package pers.roinflam.kuvalich.platform;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;

/**
 * 任意实体身上跟着实体存档走的自定义数据（Forge 的 {@code getPersistentData()}）。
 * <p>
 * 玩家的数据走 {@code KuvaPlayerData}；这里只给非玩家实体用，
 * 例如死者身上的掉落归属标记（别的模组写、本模组读，键名不能变）。
 * </p>
 */
public interface PlatformEntityData {

    /** 挂在实体上的那一份，改了就是改实体的数据；没有时建一份挂上。 */
    CompoundTag get(Entity entity);
}
