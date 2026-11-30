package pers.roinflam.kuvalich.forge.item;

import pers.roinflam.kuvalich.item.Kuva;

public class ForgeKuva extends Kuva {

    public ForgeKuva() {
        super();
    }

    @Override
    public String rendererClassName() {
        return "pers.roinflam.kuvalich.client.renderer.KuvaItemRenderer";
    }
}
