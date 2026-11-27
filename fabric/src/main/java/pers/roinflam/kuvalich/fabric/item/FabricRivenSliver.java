package pers.roinflam.kuvalich.fabric.item;

import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import pers.roinflam.kuvalich.item.RivenSliver;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.client.RenderProvider;

import org.jetbrains.annotations.NotNull;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class FabricRivenSliver extends RivenSliver {

    private final Supplier<Object> renderProvider = GeoItem.makeRenderer(this);

    public FabricRivenSliver(@NotNull Properties properties) {
        super(properties);
    }

    @Override
    public void createRenderer(Consumer<Object> consumer) {
        consumer.accept(new RenderProvider() {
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

    @Override
    public Supplier<Object> getRenderProvider() {
        return this.renderProvider;
    }
}
