package pers.roinflam.kuvalich.platform;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import pers.roinflam.kuvalich.data.CommonEntityData;

/**
 * 任意实体身上跟着实体存档走的自定义数据（1.20.1 Forge 的 {@code getPersistentData()}）。两个加载器共用 common 里的实现，
 * 存在实体 NBT 的 {@code KuvaLichData} 键下。
 * <p>
 * 玩家的数据走 {@code KuvaPlayerData}；这里只给非玩家实体用，
 * 例如死者身上的掉落归属标记（别的模组写、本模组读，键名不能变）。
 * </p>
 */
public interface PlatformEntityData {

    static PlatformEntityData get() {
        return CommonEntityData.INSTANCE;
    }

    /** 挂在实体上的那一份，改了就是改实体的数据；没有时建一份挂上。 */
    CompoundTag get(Entity entity);
}
