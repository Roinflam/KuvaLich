package pers.roinflam.kuvalich.mc112.entity;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.management.PlayerList;
import pers.roinflam.kuvalich.mc112.util.Reflect;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

// 1.20.1 PlayerList#save(ServerPlayer) 只存这一个玩家；1.12.2 对应的 writePlayerData 是 protected
public final class PlayerListSave {

    private static final Method WRITE_PLAYER_DATA =
            Reflect.method(PlayerList.class, "writePlayerData", "func_72391_b", EntityPlayerMP.class);

    private PlayerListSave() {
    }

    public static void save(PlayerList list, EntityPlayerMP player) {
        try {
            WRITE_PLAYER_DATA.invoke(list, player);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException re) {
                throw re;
            }
            if (cause instanceof Error err) {
                throw err;
            }
            throw new IllegalStateException(cause);
        }
    }
}
