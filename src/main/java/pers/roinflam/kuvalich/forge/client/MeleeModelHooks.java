package pers.roinflam.kuvalich.forge.client;

import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ModelBakery;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.registry.IRegistry;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.relauncher.Side;
import pers.roinflam.kuvalich.client.gui.WeaponIcons;
import pers.roinflam.kuvalich.client.renderer.MeleeModel;
import pers.roinflam.kuvalich.client.renderer.MeleeParts;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.Reference;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * 近战武器的界面图标和活动分件不是哪件物品自己的模型，1.12.2 只能挂在某件物品的模型变体上让模型加载器去加载
 * （挂在哪件都一样，这里挂电锯），烘焙完再从模型表里取出来，把各武器的主体模型换成 {@link MeleeModel}。
 */
@Mod.EventBusSubscriber(value = Side.CLIENT, modid = Reference.MOD_ID)
public final class MeleeModelHooks {

    private MeleeModelHooks() {
    }

    // 物品表对没注册的名字返回空气，不返回 null
    @Nullable
    private static Item item(ResourceLocation id) {
        return ForgeRegistries.ITEMS.containsKey(id) ? ForgeRegistries.ITEMS.getValue(id) : null;
    }

    @SubscribeEvent
    public static void onModelRegistry(ModelRegistryEvent event) {
        Item anchor = item(KuvaIds.of(Reference.MOD_ID, "kuva_ghoulsaw"));
        if (anchor == null) {
            return;
        }
        List<ResourceLocation> models = new ArrayList<>();
        MeleeParts.registerModels(models::add);
        WeaponIcons.registerModels(models::add);
        ModelLoader.registerItemVariants(anchor, models.toArray(new ResourceLocation[0]));
    }

    @SubscribeEvent
    public static void onModelBake(ModelBakeEvent event) {
        IRegistry<ModelResourceLocation, IBakedModel> registry = event.getModelRegistry();
        IBakedModel missing = registry.getObject(ModelBakery.MODEL_MISSING);
        MeleeParts.bake(registry);
        for (ResourceLocation id : WeaponIcons.items()) {
            Item item = item(id);
            ModelResourceLocation key = new ModelResourceLocation(id, "inventory");
            IBakedModel base = registry.getObject(key);
            if (item == null || base == null || base == missing) {
                continue;
            }
            registry.putObject(key, new MeleeModel(base, WeaponIcons.icon(registry, id), MeleeParts.of(item)));
        }
    }
}
