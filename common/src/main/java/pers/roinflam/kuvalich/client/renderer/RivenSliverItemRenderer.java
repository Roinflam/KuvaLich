package pers.roinflam.kuvalich.client.renderer;

import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import pers.roinflam.kuvalich.client.model.RivenSliverItemModel;
import pers.roinflam.kuvalich.item.RivenSliver;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.renderer.GeoItemRenderer;

/**
 * 裂罅碎块（RivenSliver）物品GeckoLib渲染器
 */
public class RivenSliverItemRenderer extends GeoItemRenderer<RivenSliver> {

    public RivenSliverItemRenderer() {
        super(new RivenSliverItemModel());
    }

    /** 渲染器等第一次画这个物品时再建 */
    public static GeoRenderProvider provider() {
        return new GeoRenderProvider() {
            private RivenSliverItemRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getGeoItemRenderer() {
                if (this.renderer == null) {
                    this.renderer = new RivenSliverItemRenderer();
                }
                return this.renderer;
            }
        };
    }
}
