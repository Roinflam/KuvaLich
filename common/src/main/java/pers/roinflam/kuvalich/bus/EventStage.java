package pers.roinflam.kuvalich.bus;

/**
 * 一个事件类分几个阶段发的（世界渲染那种），监听在 {@link SubscribeEvent#stage()} 上写自己要哪几个阶段，
 * 平台转发层 {@link KuvaBus#provideStages} 报自己会发哪几个；启动末尾 {@link KuvaBus#verifyProvided()}
 * 把「有监听要、平台不发」的阶段一起报出来，漏接一个阶段不会静默不触发。
 * <p>
 * 只用来核对，不参与分发：监听方法体里原来的阶段判断照留。常量名照 Forge 1.20.1 的
 * {@code RenderLevelStageEvent.Stage}（NeoForge 1.21.1 同名），只许追加。
 * </p>
 */
public enum EventStage {
    AFTER_SKY,
    AFTER_SOLID_BLOCKS,
    AFTER_CUTOUT_MIPPED_BLOCKS_BLOCKS,
    AFTER_CUTOUT_BLOCKS,
    AFTER_ENTITIES,
    AFTER_BLOCK_ENTITIES,
    AFTER_TRANSLUCENT_BLOCKS,
    AFTER_TRIPWIRE_BLOCKS,
    AFTER_PARTICLES,
    AFTER_WEATHER,
    AFTER_LEVEL
}
