package pers.roinflam.kuvalich.forge.platform;

import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import pers.roinflam.kuvalich.capability.CapabilityRegistryHandler;
import pers.roinflam.kuvalich.capability.RequiemCard;
import pers.roinflam.kuvalich.capability.WarframeModules;
import pers.roinflam.kuvalich.platform.KuvaPlayerData;
import pers.roinflam.kuvalich.utils.Reference;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * 能力照旧挂在 {@link CapabilityRegistryHandler}，这里只是取；玩家对象移除后取到 null。
 * persisted 就是 {@code ForgeData.PlayerPersisted}，存档路径不变。
 * <p>
 * 1.12.2：旧玩家对象的能力不会失效，「移除了」改看服务端的 {@code isDead}（死亡 20 tick 后、重生和出末地换掉的旧对象都是）。
 * 1.20.1 在这两个时刻让能力失效，客户端的玩家不会被移除，所以只在服务端判。
 * </p>
 */
public final class ForgePlayerData implements KuvaPlayerData {

    private static final Set<EntityPlayer> REVIVED = Collections.synchronizedSet(
            Collections.newSetFromMap(new WeakHashMap<>()));

    /** 测试要读已移除对象上的数据时用，对应 1.20.1 的 reviveCaps。 */
    public static void revive(EntityPlayer player) {
        REVIVED.add(player);
    }

    public static void invalidate(EntityPlayer player) {
        REVIVED.remove(player);
    }

    private static boolean removed(EntityPlayer player) {
        return player.isDead && !player.world.isRemote && !REVIVED.contains(player);
    }

    @Override
    @Nullable
    public RequiemCard card(EntityPlayer player) {
        return removed(player) ? null : player.getCapability(CapabilityRegistryHandler.REQUIEM_CARD, null);
    }

    @Override
    @Nullable
    public WarframeModules modules(EntityPlayer player) {
        return removed(player) ? null : player.getCapability(CapabilityRegistryHandler.WARFRAME_MODULES, null);
    }

    @Override
    public NBTTagCompound persistedRead(EntityPlayer player) {
        return player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
    }

    @Override
    public NBTTagCompound persistedForWrite(EntityPlayer player) {
        NBTTagCompound data = player.getEntityData();
        if (!data.hasKey(EntityPlayer.PERSISTED_NBT_TAG, Constants.NBT.TAG_COMPOUND)) {
            data.setTag(EntityPlayer.PERSISTED_NBT_TAG, new NBTTagCompound());
        }
        return data.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
    }

    @Override
    public NBTTagCompound volatileData(EntityPlayer player) {
        return player.getEntityData();
    }

    /** 往玩家身上挂两个能力。泛型事件只能挂 Forge 总线，订阅留在壳里。 */
    @Mod.EventBusSubscriber(modid = Reference.MOD_ID)
    public static final class Events {

        private Events() {
        }

        @SubscribeEvent
        public static void attachCapabilities(AttachCapabilitiesEvent<Entity> event) {
            CapabilityRegistryHandler.attachCapabilities(event);
        }
    }
}
