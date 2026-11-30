package pers.roinflam.kuvalich.mc112.util;

import net.minecraft.world.World;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.relauncher.Side;

import javax.annotation.Nonnull;

public final class Sides {

    private Sides() {
    }

    public static boolean isClient(@Nonnull World world) {
        return world.isRemote;
    }

    // 物理侧：专用服上恒为 false，单人世界的内置服线程上也是 true
    public static boolean isPhysicalClient() {
        return FMLCommonHandler.instance().getSide() == Side.CLIENT;
    }

    public static boolean isServerThread() {
        return FMLCommonHandler.instance().getEffectiveSide() == Side.SERVER;
    }

    // 1.12.2 的 onMessage 在网络线程上调，碰世界之前要切回对应一端的主线程
    public static void runOnWorldThread(@Nonnull MessageContext ctx, @Nonnull Runnable task) {
        FMLCommonHandler.instance().getWorldThread(ctx.netHandler).addScheduledTask(task);
    }
}
