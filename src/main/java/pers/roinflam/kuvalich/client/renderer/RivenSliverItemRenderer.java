package pers.roinflam.kuvalich.client.renderer;

import pers.roinflam.kuvalich.client.model.RivenSliverItemModel;
import pers.roinflam.kuvalich.item.RivenSliver;
import pers.roinflam.kuvalich.mc112.geo.client.GeoItemRenderer;

/**
 * 裂罅碎块（RivenSliver）物品GeckoLib渲染器
 */
public class RivenSliverItemRenderer extends GeoItemRenderer<RivenSliver> {

    public RivenSliverItemRenderer() {
        super(new RivenSliverItemModel());
    }
}