package pers.roinflam.kuvalich.forge.platform;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;
import pers.roinflam.kuvalich.capability.CapabilityRegistryHandler;
import pers.roinflam.kuvalich.capability.RequiemCard;
import pers.roinflam.kuvalich.capability.WarframeModules;
import pers.roinflam.kuvalich.platform.KuvaPlayerData;

import javax.annotation.Nullable;

/**
 * 能力照旧挂在 {@link CapabilityRegistryHandler}，这里只是取；玩家对象移除后能力失效，取到 null。
 * persisted 就是 {@code ForgeData.PlayerPersisted}，存档路径不变。
 */
public final class ForgePlayerData implements KuvaPlayerData {

    @Override
    @Nullable
    public RequiemCard card(Player player) {
        return player.getCapability(CapabilityRegistryHandler.REQUIEM_CARD).orElse(null);
    }

    @Override
    @Nullable
    public WarframeModules modules(Player player) {
        return player.getCapability(CapabilityRegistryHandler.WARFRAME_MODULES).orElse(null);
    }

    @Override
    public CompoundTag persistedRead(Player player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
    }

    @Override
    public CompoundTag persistedForWrite(Player player) {
        CompoundTag data = player.getPersistentData();
        if (!data.contains(Player.PERSISTED_NBT_TAG, Tag.TAG_COMPOUND)) {
            data.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        }
        return data.getCompound(Player.PERSISTED_NBT_TAG);
    }

    @Override
    public CompoundTag volatileData(Player player) {
        return player.getPersistentData();
    }
}
