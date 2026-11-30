package pers.roinflam.kuvalich.bus.event.client;

import pers.roinflam.kuvalich.mc112.gui.PoseStack;
import pers.roinflam.kuvalich.mc112.render.MultiBufferSource;
import net.minecraft.util.EnumHand;
import pers.roinflam.kuvalich.bus.Event;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

// Forge: RenderHandEvent；NeoForge 1.21.1: RenderHandEvent
// 第一人称每只手画之前各发一次，取消就不画这只手
public abstract class RenderHandEvent extends Event implements ICancellableEvent {

    public abstract EnumHand getHand();

    public abstract PoseStack getPoseStack();

    public abstract MultiBufferSource getMultiBufferSource();

    public abstract int getPackedLight();
}
