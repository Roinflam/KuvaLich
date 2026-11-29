package pers.roinflam.kuvalich.forge.platform;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * 延时任务的服务端 tick 监听。直接挂 NeoForge 总线、不进自带总线：它是第一次排任务时才登记的，
 * 在监听表里的位置要和改造前一样（同为 NORMAL、实例监听、登记时刻相同）。
 */
public final class TaskTickerHook {

    private final Runnable tickStart;

    TaskTickerHook(Runnable tickStart) {
        this.tickStart = tickStart;
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Pre evt) {
        tickStart.run();
    }
}
