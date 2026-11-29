package pers.roinflam.kuvalich.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.jetbrains.annotations.Nullable;
import pers.roinflam.kuvalich.capability.RequiemCard;
import pers.roinflam.kuvalich.capability.WarframeModules;

/**
 * 由 {@code mixin/PlayerDataMixin} 加到每个玩家对象上的字段。这里读到的是字段本身，不管玩家有没有被移除；
 * 业务代码走 {@link CommonPlayerData}。
 */
public interface KuvaPlayerStore {

    RequiemCard kuvalich$card();

    WarframeModules kuvalich$modules();

    /** 从没写过时是 null。 */
    @Nullable
    CompoundTag kuvalich$persisted();

    void kuvalich$setPersisted(@Nullable CompoundTag persisted);

    /** 固定格子里读不出、挪出来等着补发的条目，见 {@link PlayerDataIO}；不会是 null。 */
    ListTag kuvalich$legacy();

    void kuvalich$setLegacy(ListTag legacy);

    /** 整棵读不出、原样留着的旧数据；没有是 null。 */
    @Nullable
    CompoundTag kuvalich$legacyRaw();

    void kuvalich$setLegacyRaw(@Nullable CompoundTag legacyRaw);

    int kuvalich$dataOverride();

    void kuvalich$setDataOverride(int override);
}
