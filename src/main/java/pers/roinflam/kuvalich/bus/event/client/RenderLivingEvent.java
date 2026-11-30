package pers.roinflam.kuvalich.bus.event.client;

import pers.roinflam.kuvalich.mc112.gui.PoseStack;
import net.minecraft.client.model.ModelBase;
import pers.roinflam.kuvalich.mc112.render.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.entity.EntityLivingBase;
import pers.roinflam.kuvalich.bus.Event;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

// Forge: RenderLivingEvent；NeoForge 1.21.1: RenderLivingEvent
// 类型参数照 Forge 留着，监听里 RenderLivingEvent.Post<?, ?> 的写法不用改。1.12.2 的模型类不带类型参数，渲染器只有一个
public abstract class RenderLivingEvent<T extends EntityLivingBase, M extends ModelBase> extends Event {

    public abstract EntityLivingBase getEntity();

    public abstract RenderLivingBase<T> getRenderer();

    public abstract float getPartialTick();

    public abstract PoseStack getPoseStack();

    public abstract MultiBufferSource getMultiBufferSource();

    public abstract int getPackedLight();

    /** 1.12.2：实体在镜头坐标系里的渲染位置，同 Forge 事件的 {@code getX/getY/getZ} */
    public abstract double getX();

    public abstract double getY();

    public abstract double getZ();

    /** 生物渲染器画之前。取消就这一帧不画这个生物，也不发 {@link Post}。 */
    public abstract static class Pre<T extends EntityLivingBase, M extends ModelBase> extends RenderLivingEvent<T, M>
            implements ICancellableEvent {
    }

    public abstract static class Post<T extends EntityLivingBase, M extends ModelBase> extends RenderLivingEvent<T, M> {
    }
}
