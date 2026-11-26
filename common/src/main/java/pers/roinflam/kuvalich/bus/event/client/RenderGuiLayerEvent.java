package pers.roinflam.kuvalich.bus.event.client;

import net.minecraft.resources.ResourceLocation;
import pers.roinflam.kuvalich.bus.Event;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

// Forge: RenderGuiOverlayEvent；NeoForge 1.21.1: RenderGuiLayerEvent
public abstract class RenderGuiLayerEvent extends Event {

    /** 层的 id，Forge 上是 {@code getOverlay().id()}（原版层是 {@code minecraft:} 命名空间下的那些名字）。 */
    public abstract ResourceLocation getName();

    /** 取消就这一层这一帧不画。 */
    public abstract static class Pre extends RenderGuiLayerEvent implements ICancellableEvent {
    }
}
