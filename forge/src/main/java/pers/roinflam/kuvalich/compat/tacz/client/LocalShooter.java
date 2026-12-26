package pers.roinflam.kuvalich.compat.tacz.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;

public final class LocalShooter {
    private LocalShooter() {}

    /** 单人时服务端线程也会走到，那边不能拿客户端玩家顶替。 */
    public static LivingEntity get() {
        var mc = Minecraft.getInstance();
        return mc != null && mc.isSameThread() ? mc.player : null;
    }
}
