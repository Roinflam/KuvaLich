package pers.roinflam.kuvalich.fabric.event.logic;

import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.server.level.ServerPlayer;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.PlayerEvent;
import pers.roinflam.kuvalich.fabric.platform.FabricPlayerData;
import pers.roinflam.kuvalich.utils.LogUtil;

/**
 * 死亡重生、从末地回来时把模组数据搬到新玩家对象上，再发换身事件。
 * <p>
 * {@code COPY_FROM} 挂在 {@code restoreFrom} 末尾，这时旧玩家已经从世界移除，{@code card()} / {@code modules()} 在它身上取到 null
 * （Forge 版是先 reviveCaps 再读），所以这里直接读字段。先后照 Forge：先交死亡后保留的那棵数据，再复制两份数据，最后发事件，
 * 监听里读到的都已经是新对象上的。
 * </p>
 */
public final class CloneHandler {

    private static boolean registered;

    private CloneHandler() {
    }

    public static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;
        ServerPlayerEvents.COPY_FROM.register(CloneHandler::copy);
        KuvaBus.provide(PlayerEvent.Clone.class);
    }

    // alive = 从末地回来（没死）
    static void copy(ServerPlayer oldPlayer, ServerPlayer newPlayer, boolean alive) {
        FabricPlayerData.carryPersisted(oldPlayer, newPlayer);
        try {
            FabricPlayerData.cardIgnoringRemoval(newPlayer)
                    .clone(FabricPlayerData.cardIgnoringRemoval(oldPlayer));
            FabricPlayerData.modulesIgnoringRemoval(newPlayer)
                    .clone(FabricPlayerData.modulesIgnoringRemoval(oldPlayer));
        } catch (Exception e) {
            // 同 Forge 版：复制出错只记日志，不让重生半途崩掉
            LogUtil.error("克隆玩家数据时出错: " + newPlayer.getName().getString(), e);
        }
        KuvaBus.post(new PlayerEvent.Clone(newPlayer, oldPlayer, !alive));
    }
}
