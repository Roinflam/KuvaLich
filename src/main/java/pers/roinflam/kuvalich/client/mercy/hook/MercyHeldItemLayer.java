package pers.roinflam.kuvalich.client.mercy.hook;

import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.EntityLivingBase;
import pers.roinflam.kuvalich.client.mercy.MercyPose;
import pers.roinflam.kuvalich.mc112.util.Reflect;
import pers.roinflam.kuvalich.utils.LogUtil;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * 处决时不画手里的物品：处决期间手腕上弹出的刀替代手里的东西，原来拿的武器整层不画。
 *
 * <p>1.12.2 不注入，把玩家渲染器图层表里的手持物图层换成这一层，处决期间跳过、其余时候原样转给原来那层。
 * 每个渲染器第一次画玩家时换一次，原来的先后不变。</p>
 */
public final class MercyHeldItemLayer implements LayerRenderer<EntityLivingBase> {

    private static final Set<RenderLivingBase<?>> WRAPPED = Collections.newSetFromMap(new WeakHashMap<>());
    @Nullable
    private static Field layersField;
    private static boolean failed;

    private final LayerRenderer<EntityLivingBase> inner;

    private MercyHeldItemLayer(LayerRenderer<EntityLivingBase> inner) {
        this.inner = inner;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void wrap(RenderLivingBase<?> renderer) {
        if (failed || !WRAPPED.add(renderer)) {
            return;
        }
        if (layersField == null) {
            layersField = Reflect.fieldOrNull(RenderLivingBase.class, "layerRenderers", "field_177097_h");
            if (layersField == null) {
                failed = true;
                LogUtil.warn("找不到玩家渲染器的图层表，处决期间手里的物品照常显示");
                return;
            }
        }
        List<LayerRenderer> layers = Reflect.get(layersField, renderer);
        for (int i = 0; i < layers.size(); i++) {
            if (layers.get(i) instanceof LayerHeldItem) {
                layers.set(i, new MercyHeldItemLayer(layers.get(i)));
            }
        }
    }

    @Override
    public void doRenderLayer(EntityLivingBase entity, float limbSwing, float limbSwingAmount, float partialTicks,
                              float ageInTicks, float netHeadYaw, float headPitch, float scale) {
        if (!MercyPose.hidesHeldItems(entity)) {
            inner.doRenderLayer(entity, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch,
                    scale);
        }
    }

    @Override
    public boolean shouldCombineTextures() {
        return inner.shouldCombineTextures();
    }
}
