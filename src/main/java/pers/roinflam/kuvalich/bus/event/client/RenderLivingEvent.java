package pers.roinflam.kuvalich.bus.event.client;

import pers.roinflam.kuvalich.mc112.gui.PoseStack;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.entity.EntityLivingBase;
import pers.roinflam.kuvalich.bus.Event;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

// Forge: RenderLivingEvent；NeoForge 1.21.1: RenderLivingEvent
// 类型参数照 Forge 留着，监听里 RenderLivingEvent.Post<?, ?> 和 getRenderer().getModel() 的写法不用改
public abstract class RenderLivingEvent<T extends EntityLivingBase, M extends ModelBase<T>> extends Event {

    public abstract EntityLivingBase getEntity();

    public abstract RenderLivingBase<T, M> getRenderer();

    public abstract float getPartialTick();

    public abstract PoseStack getPoseStack();

    public abstract MultiBufferSource getMultiBufferSource();

    public abstract int getPackedLight();

    /** 生物渲染器画之前。取消就这一帧不画这个生物，也不发 {@link Post}。 */
    public abstract static class Pre<T extends EntityLivingBase, M extends ModelBase<T>> extends RenderLivingEvent<T, M>
            implements ICancellableEvent {
    }

    public abstract static class Post<T extends EntityLivingBase, M extends ModelBase<T>> extends RenderLivingEvent<T, M> {
    }
}
