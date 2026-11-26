package pers.roinflam.kuvalich.bus.event.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import pers.roinflam.kuvalich.bus.Event;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

// Forge: RenderHandEvent；NeoForge 1.21.1: RenderHandEvent
// 第一人称每只手画之前各发一次，取消就不画这只手
public abstract class RenderHandEvent extends Event implements ICancellableEvent {

    public abstract InteractionHand getHand();

    public abstract PoseStack getPoseStack();

    public abstract MultiBufferSource getMultiBufferSource();

    public abstract int getPackedLight();
}
