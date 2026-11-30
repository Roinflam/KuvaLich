package pers.roinflam.kuvalich.forge.item;

import pers.roinflam.kuvalich.item.RivenSliver;

public class ForgeRivenSliver extends RivenSliver {

    public ForgeRivenSliver() {
        super();
    }

    @Override
    public String rendererClassName() {
        return "pers.roinflam.kuvalich.client.renderer.RivenSliverItemRenderer";
    }
}
