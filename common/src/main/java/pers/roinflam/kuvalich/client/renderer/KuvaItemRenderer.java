package pers.roinflam.kuvalich.client.renderer;

import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import pers.roinflam.kuvalich.client.model.KuvaItemModel;
import pers.roinflam.kuvalich.item.Kuva;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.renderer.GeoItemRenderer;

/**
 * 赤毒（Kuva）物品GeckoLib渲染器
 */
public class KuvaItemRenderer extends GeoItemRenderer<Kuva> {

    public KuvaItemRenderer() {
        super(new KuvaItemModel());
    }

    /** 渲染器等第一次画这个物品时再建 */
    public static GeoRenderProvider provider() {
        return new GeoRenderProvider() {
            private KuvaItemRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getGeoItemRenderer() {
                if (this.renderer == null) {
                    this.renderer = new KuvaItemRenderer();
                }
                return this.renderer;
            }
        };
    }
}
