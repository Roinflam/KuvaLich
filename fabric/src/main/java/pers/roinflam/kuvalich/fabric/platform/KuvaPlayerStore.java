package pers.roinflam.kuvalich.fabric.platform;

import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;
import pers.roinflam.kuvalich.capability.RequiemCard;
import pers.roinflam.kuvalich.capability.WarframeModules;

/**
 * 由 {@code mixin/logic/data/PlayerDataMixin} 加到每个玩家对象上的字段。这里读到的是字段本身，不管玩家有没有被移除；
 * 业务代码走 {@link FabricPlayerData}。
 */
public interface KuvaPlayerStore {

    RequiemCard kuvalich$card();

    WarframeModules kuvalich$modules();

    /** 从没写过时是 null。 */
    @Nullable
    CompoundTag kuvalich$persisted();

    void kuvalich$setPersisted(@Nullable CompoundTag persisted);

    int kuvalich$dataOverride();

    void kuvalich$setDataOverride(int override);
}
