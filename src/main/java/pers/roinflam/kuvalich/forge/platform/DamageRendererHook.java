package pers.roinflam.kuvalich.forge.platform;

import pers.roinflam.kuvalich.mc112.gui.PoseStack;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.function.Consumer;

/**
 * 伤害数字的两个监听。第一次用到伤害数字时才挂上 Forge 总线，不进自带总线，
 * 在 Forge 监听表里的位置要和改造前一样（都是 NORMAL 的实例监听、登记时刻相同）。
 */
public final class DamageRendererHook {

    private final Runnable clientTickEnd;
    private final Consumer<PoseStack> afterParticles;

    DamageRendererHook(Runnable clientTickEnd, Consumer<PoseStack> afterParticles) {
        this.clientTickEnd = clientTickEnd;
        this.afterParticles = afterParticles;
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent evt) {
        if (evt.phase == TickEvent.Phase.END) {
            clientTickEnd.run();
        }
    }

    @SubscribeEvent
    public void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            afterParticles.accept(event.getPoseStack());
        }
    }
}
