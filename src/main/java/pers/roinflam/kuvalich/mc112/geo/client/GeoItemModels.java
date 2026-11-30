package pers.roinflam.kuvalich.mc112.geo.client;

import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.tileentity.TileEntityItemStackRenderer;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.relauncher.Side;
import pers.roinflam.kuvalich.mc112.geo.GeoItem;
import pers.roinflam.kuvalich.utils.Reference;

/**
 * 1.12.2：给本模组的 GeckoLib 物品挂上渲染器，并把物品模型指到 {@code models/item/<名字>.json}（写 {@code builtin/entity}）。
 * 渲染器类由 {@link GeoItem#rendererClassName()} 给出。
 */
@Mod.EventBusSubscriber(value = Side.CLIENT, modid = Reference.MOD_ID)
public final class GeoItemModels {

    private GeoItemModels() {
    }

    @SubscribeEvent
    public static void onModelRegistry(ModelRegistryEvent event) {
        for (Item item : ForgeRegistries.ITEMS) {
            ResourceLocation id = item.getRegistryName();
            if (id == null || !Reference.MOD_ID.equals(id.getResourceDomain()) || !(item instanceof GeoItem)) {
                continue;
            }
            String rendererClass = ((GeoItem) item).rendererClassName();
            if (rendererClass == null) {
                continue;
            }
            item.setTileEntityItemStackRenderer(create(rendererClass));
            ModelLoader.setCustomModelResourceLocation(item, 0, new ModelResourceLocation(id, "inventory"));
        }
    }

    private static TileEntityItemStackRenderer create(String className) {
        try {
            return (TileEntityItemStackRenderer) Class.forName(className).getConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot create item renderer " + className, e);
        }
    }
}
