// 改写自卡利亚式附魔（CarianStyle）1.20.1 Fabric 版的 CarianEntityData，CC BY-NC-SA 4.0
package pers.roinflam.kuvalich.data;

import net.minecraft.nbt.CompoundTag;

/**
 * 由 {@code mixin/EntityDataMixin} 加到每个实体上：跟着实体存档走的自定义数据，对应 1.20.1 Forge 的 {@code getPersistentData}。
 * <p>
 * 存在实体 NBT 的 {@code KuvaLichData} 键下，两个加载器一样，不进 NeoForge 的 {@code NeoForgeData}。
 * </p>
 */
public interface KuvaEntityStore {

    /** 没有时当场建一个空的挂上，不会返回 null。 */
    CompoundTag kuvalich$entityData();
}
