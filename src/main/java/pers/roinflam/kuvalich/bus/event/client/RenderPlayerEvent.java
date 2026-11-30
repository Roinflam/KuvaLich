package pers.roinflam.kuvalich.bus.event.client;

import pers.roinflam.kuvalich.mc112.gui.PoseStack;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.entity.player.EntityPlayer;
import pers.roinflam.kuvalich.bus.Event;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

// Forge: RenderPlayerEvent；NeoForge 1.21.1: RenderPlayerEvent
public abstract class RenderPlayerEvent extends Event {

    public abstract EntityPlayer getEntity();

    public abstract RenderPlayer getRenderer();

    public abstract float getPartialTick();

    public abstract PoseStack getPoseStack();

    /** 1.12.2：实体在镜头坐标系里的渲染位置，同 Forge 事件的 {@code getX/getY/getZ} */
    public abstract double getX();

    public abstract double getY();

    public abstract double getZ();

    /** 玩家渲染器画之前。取消就这一帧不画这个玩家，也不发 {@link Post}。 */
    public abstract static class Pre extends RenderPlayerEvent implements ICancellableEvent {
    }

    public abstract static class Post extends RenderPlayerEvent {
    }
}
