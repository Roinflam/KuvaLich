package pers.roinflam.kuvalich.bus.event.client;

import pers.roinflam.kuvalich.mc112.gui.PoseStack;
import pers.roinflam.kuvalich.mc112.render.Camera;
import net.minecraft.client.renderer.culling.Frustum;
import pers.roinflam.kuvalich.mc112.math.Matrix4f;
import pers.roinflam.kuvalich.bus.Event;
import pers.roinflam.kuvalich.bus.EventStage;

// Forge: RenderLevelStageEvent；NeoForge 1.21.1: RenderLevelStageEvent
// 一个事件类分阶段发，监听在注解的 stage 上写自己要哪几个阶段，平台没发的阶段启动时会报出来
public abstract class RenderLevelStageEvent extends Event {

    public abstract EventStage getStage();

    public abstract PoseStack getPoseStack();

    public abstract Matrix4f getProjectionMatrix();

    public abstract float getPartialTick();

    public abstract Camera getCamera();

    public abstract Frustum getFrustum();

    /**
     * 让监听里原来的 {@code event.getStage() != RenderLevelStageEvent.Stage.X} 不用改就能编译。
     * 注解里只能写枚举常量本身，那里写 {@link EventStage}。
     */
    public static final class Stage {
        public static final EventStage AFTER_SKY = EventStage.AFTER_SKY;
        public static final EventStage AFTER_SOLID_BLOCKS = EventStage.AFTER_SOLID_BLOCKS;
        public static final EventStage AFTER_CUTOUT_MIPPED_BLOCKS_BLOCKS = EventStage.AFTER_CUTOUT_MIPPED_BLOCKS_BLOCKS;
        public static final EventStage AFTER_CUTOUT_BLOCKS = EventStage.AFTER_CUTOUT_BLOCKS;
        public static final EventStage AFTER_ENTITIES = EventStage.AFTER_ENTITIES;
        public static final EventStage AFTER_BLOCK_ENTITIES = EventStage.AFTER_BLOCK_ENTITIES;
        public static final EventStage AFTER_TRANSLUCENT_BLOCKS = EventStage.AFTER_TRANSLUCENT_BLOCKS;
        public static final EventStage AFTER_TRIPWIRE_BLOCKS = EventStage.AFTER_TRIPWIRE_BLOCKS;
        public static final EventStage AFTER_PARTICLES = EventStage.AFTER_PARTICLES;
        public static final EventStage AFTER_WEATHER = EventStage.AFTER_WEATHER;
        public static final EventStage AFTER_LEVEL = EventStage.AFTER_LEVEL;

        private Stage() {
        }
    }
}
