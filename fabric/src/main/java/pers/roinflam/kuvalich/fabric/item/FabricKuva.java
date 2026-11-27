package pers.roinflam.kuvalich.fabric.item;

import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import pers.roinflam.kuvalich.item.Kuva;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.client.RenderProvider;

import org.jetbrains.annotations.NotNull;
import java.util.function.Consumer;
import java.util.function.Supplier;

// 专用服上 makeRenderer 给的是空供应器，createRenderer 不会被调，渲染器类不会加载
public class FabricKuva extends Kuva {

    private final Supplier<Object> renderProvider = GeoItem.makeRenderer(this);

    public FabricKuva(@NotNull Properties properties) {
        super(properties);
    }

    @Override
    public void createRenderer(Consumer<Object> consumer) {
        consumer.accept(new RenderProvider() {
            private BlockEntityWithoutLevelRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (this.renderer == null) {
                    this.renderer = new pers.roinflam.kuvalich.client.renderer.KuvaItemRenderer();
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
