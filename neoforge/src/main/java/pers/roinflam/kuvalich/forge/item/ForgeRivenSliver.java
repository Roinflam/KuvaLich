package pers.roinflam.kuvalich.forge.item;

import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import pers.roinflam.kuvalich.item.RivenSliver;

import javax.annotation.Nonnull;
import java.util.function.Consumer;

public class ForgeRivenSliver extends RivenSliver {

    public ForgeRivenSliver(@Nonnull Properties properties) {
        super(properties);
    }

    @Override
    public void initializeClient(@Nonnull Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            private BlockEntityWithoutLevelRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (this.renderer == null) {
                    this.renderer = new pers.roinflam.kuvalich.client.renderer.RivenSliverItemRenderer();
                }
                return this.renderer;
            }
        });
    }
}
