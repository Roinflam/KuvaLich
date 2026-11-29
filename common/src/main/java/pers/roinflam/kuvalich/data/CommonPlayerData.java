package pers.roinflam.kuvalich.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.PlayerEvent;
import pers.roinflam.kuvalich.capability.RequiemCard;
import pers.roinflam.kuvalich.capability.WarframeModules;
import pers.roinflam.kuvalich.platform.KuvaPlayerData;
import pers.roinflam.kuvalich.utils.LogUtil;

/**
 * 玩家数据存在玩家对象的 mixin 字段里（{@link KuvaPlayerStore}），两个加载器共用。
 * <p>
 * {@link #card} / {@link #modules} 在玩家对象被移除时给 null，对应 1.20.1 Forge 的能力失效：原版只在
 * {@code removePlayerImmediately} 这类 {@code remove} 里移除玩家，在换维度时恢复，Forge 正好在这几处
 * {@code invalidateCaps} / {@code revive}，所以直接看 {@code isRemoved()} 就和以前一致。
 * </p>
 */
public final class CommonPlayerData implements KuvaPlayerData {

    public static final CommonPlayerData INSTANCE = new CommonPlayerData();

    // 测试临时恢复 / 失效时记下当时是不是移除状态，状态一变就作废，不会留成一个永久标记
    private static final int OVERRIDE_NONE = 0;
    private static final int VALID_WHILE_REMOVED = 1;
    private static final int INVALID_WHILE_REMOVED = 2;
    private static final int VALID_WHILE_PRESENT = 3;
    private static final int INVALID_WHILE_PRESENT = 4;

    private CommonPlayerData() {
    }

    @Override
    @Nullable
    public RequiemCard card(Player player) {
        return available(player) ? store(player).kuvalich$card() : null;
    }

    @Override
    @Nullable
    public WarframeModules modules(Player player) {
        return available(player) ? store(player).kuvalich$modules() : null;
    }

    @Override
    public CompoundTag persistedRead(Player player) {
        CompoundTag persisted = store(player).kuvalich$persisted();
        return persisted != null ? persisted : new CompoundTag();
    }

    @Override
    public CompoundTag persistedForWrite(Player player) {
        KuvaPlayerStore store = store(player);
        CompoundTag persisted = store.kuvalich$persisted();
        if (persisted == null) {
            persisted = new CompoundTag();
            store.kuvalich$setPersisted(persisted);
        }
        return persisted;
    }

    @Override
    public CompoundTag volatileData(Player player) {
        return ((KuvaEntityStore) player).kuvalich$entityData();
    }

    /**
     * 死亡重生、从末地回来：{@code ServerPlayer.restoreFrom} 末尾调。这时旧玩家已经从世界移除，
     * {@link #card} 在它身上取到 null，所以直接读字段。先交死亡后保留的那棵数据和待补发的条目，再复制两份数据，
     * 最后发换身事件，监听里读到的都已经是新对象上的。两个加载器自己的换身事件都不转进本模组总线，这里是唯一一处。
     *
     * @param alive 从末地回来（没死）
     */
    public static void restore(ServerPlayer oldPlayer, ServerPlayer newPlayer, boolean alive) {
        KuvaPlayerStore from = store(oldPlayer);
        KuvaPlayerStore to = store(newPlayer);
        // 照 1.20.1 Forge 的 restoreFrom：旧的有才交，交的是同一个对象，不拷贝
        CompoundTag persisted = from.kuvalich$persisted();
        if (persisted != null) {
            to.kuvalich$setPersisted(persisted);
        }
        to.kuvalich$setLegacy(from.kuvalich$legacy());
        to.kuvalich$setLegacyRaw(from.kuvalich$legacyRaw());
        try {
            to.kuvalich$card().clone(from.kuvalich$card());
            to.kuvalich$modules().clone(from.kuvalich$modules());
        } catch (Exception e) {
            // 复制出错只记日志，不让重生半途崩掉
            LogUtil.error("克隆玩家数据时出错: " + newPlayer.getName().getString(), e);
        }
        KuvaBus.post(new PlayerEvent.Clone(newPlayer, oldPlayer, !alive));
    }

    /** 测试用，对应 1.20.1 Forge 的 reviveCaps / invalidateCaps。 */
    public static void overrideAvailability(Player player, boolean valid) {
        int override = player.isRemoved()
                ? (valid ? VALID_WHILE_REMOVED : INVALID_WHILE_REMOVED)
                : (valid ? VALID_WHILE_PRESENT : INVALID_WHILE_PRESENT);
        store(player).kuvalich$setDataOverride(override);
    }

    private static boolean available(Player player) {
        KuvaPlayerStore store = store(player);
        boolean removed = player.isRemoved();
        int override = store.kuvalich$dataOverride();
        if (override != OVERRIDE_NONE) {
            boolean setWhileRemoved = override == VALID_WHILE_REMOVED || override == INVALID_WHILE_REMOVED;
            if (setWhileRemoved == removed) {
                return override == VALID_WHILE_REMOVED || override == VALID_WHILE_PRESENT;
            }
            store.kuvalich$setDataOverride(OVERRIDE_NONE);
        }
        return !removed;
    }

    private static KuvaPlayerStore store(Player player) {
        return (KuvaPlayerStore) player;
    }
}
