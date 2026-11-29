package pers.roinflam.kuvalich.forge.platform;

import com.mojang.blaze3d.vertex.PoseStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import pers.roinflam.kuvalich.bus.EventStage;
import pers.roinflam.kuvalich.client.LevelStageShim;

import java.util.function.Consumer;

/**
 * 伤害数字的两个监听。第一次用到伤害数字时才挂上 NeoForge 总线，不进自带总线，
 * 在监听表里的位置要和改造前一样（都是 NORMAL 的实例监听、登记时刻相同）。
 */
public final class DamageRendererHook {

    private final Runnable clientTickEnd;
    private final Consumer<PoseStack> afterParticles;

    DamageRendererHook(Runnable clientTickEnd, Consumer<PoseStack> afterParticles) {
        this.clientTickEnd = clientTickEnd;
        this.afterParticles = afterParticles;
    }

    @SubscribeEvent
    public void onClientTick(ClientTickEvent.Post evt) {
        clientTickEnd.run();
    }

    // 不套垫片也画得对（单位阵 PoseStack 加带旋转的模型视图），套上是为了和 Fabric 那边进来时是同一种状态
    @SubscribeEvent
    public void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            PoseStack poseStack = LevelStageShim.poseStack(event.getModelViewMatrix());
            LevelStageShim.dispatch(EventStage.AFTER_PARTICLES, () -> afterParticles.accept(poseStack));
        }
    }
}
