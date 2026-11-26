package pers.roinflam.kuvalich.bus.event.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.player.Player;
import pers.roinflam.kuvalich.bus.Event;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

// Forge: RenderPlayerEvent；NeoForge 1.21.1: RenderPlayerEvent
public abstract class RenderPlayerEvent extends Event {

    public abstract Player getEntity();

    public abstract PlayerRenderer getRenderer();

    public abstract float getPartialTick();

    public abstract PoseStack getPoseStack();

    /** 玩家渲染器画之前。取消就这一帧不画这个玩家，也不发 {@link Post}。 */
    public abstract static class Pre extends RenderPlayerEvent implements ICancellableEvent {
    }

    public abstract static class Post extends RenderPlayerEvent {
    }
}
