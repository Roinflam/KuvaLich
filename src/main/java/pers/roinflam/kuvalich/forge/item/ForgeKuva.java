package pers.roinflam.kuvalich.forge.item;

import net.minecraft.client.renderer.tileentity.TileEntityItemStackRenderer;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import pers.roinflam.kuvalich.item.Kuva;

import javax.annotation.Nonnull;
import java.util.function.Consumer;

public class ForgeKuva extends Kuva {

    public ForgeKuva(@Nonnull Properties properties) {
        super(properties);
    }

    @Override
    public void initializeClient(@Nonnull Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            private TileEntityItemStackRenderer renderer;

            @Override
            public TileEntityItemStackRenderer getCustomRenderer() {
                if (this.renderer == null) {
                    this.renderer = new pers.roinflam.kuvalich.client.renderer.KuvaItemRenderer();
                }
                return this.renderer;
            }
        });
    }
}
