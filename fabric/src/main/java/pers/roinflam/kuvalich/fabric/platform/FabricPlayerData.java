package pers.roinflam.kuvalich.fabric.platform;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import pers.roinflam.kuvalich.capability.RequiemCard;
import pers.roinflam.kuvalich.capability.WarframeModules;
import pers.roinflam.kuvalich.platform.KuvaPlayerData;

/**
 * 玩家数据存在玩家对象的 mixin 字段里（{@link KuvaPlayerStore}）。
 * <p>
 * {@link #card} / {@link #modules} 在玩家对象被移除时给 null，对应 Forge 的能力失效：原版只在
 * {@code removePlayerImmediately} 这类 {@code remove} 里移除玩家，在 {@code changeDimension}、跨维度 {@code teleportTo}
 * 里恢复，Forge 正好在这几处 {@code invalidateCaps} / {@code revive}，所以直接看 {@code isRemoved()} 就和 Forge 一致。
 * </p>
 */
public final class FabricPlayerData implements KuvaPlayerData {

    // 测试临时恢复 / 失效时记下当时是不是移除状态，状态一变就作废，不会留成一个永久标记
    private static final int OVERRIDE_NONE = 0;
    private static final int VALID_WHILE_REMOVED = 1;
    private static final int INVALID_WHILE_REMOVED = 2;
    private static final int VALID_WHILE_PRESENT = 3;
    private static final int INVALID_WHILE_PRESENT = 4;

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
     * 换身复制专用：重生时旧玩家已经被移除，{@link #card} 在它身上取到 null，这里不看移除状态直接拿字段。
     * 别的地方不要用，拿着旧对象的代码靠 null 发现该换新对象了。
     */
    public static RequiemCard cardIgnoringRemoval(Player player) {
        return store(player).kuvalich$card();
    }

    /** 同 {@link #cardIgnoringRemoval}。 */
    public static WarframeModules modulesIgnoringRemoval(Player player) {
        return store(player).kuvalich$modules();
    }

    /**
     * 死亡后保留的那棵数据整份交给新玩家，死亡与否都交。照 Forge 的 {@code restoreFrom}：旧的有才交，交的是同一个对象，不拷贝。
     */
    public static void carryPersisted(Player from, Player to) {
        CompoundTag persisted = store(from).kuvalich$persisted();
        if (persisted != null) {
            store(to).kuvalich$setPersisted(persisted);
        }
    }

    /** 测试用，对应 Forge 的 reviveCaps / invalidateCaps。 */
    static void overrideAvailability(Player player, boolean valid) {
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
