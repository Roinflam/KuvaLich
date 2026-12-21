package pers.roinflam.kuvalich.client.gui;

import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ModelBakery;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.registry.IRegistry;
import pers.roinflam.kuvalich.item.weapon.WeaponTrait;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.Reference;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

public final class WeaponIcons {
    private static final String FOLDER = "item/kuva_gui/";
    // 物品 id -> 界面图标的模型名（1.12.2 的模型名不带 item/ 前缀，由模型加载器补）
    private static final Map<ResourceLocation, ResourceLocation> MODELS = new HashMap<>();

    static {
        MODELS.put(KuvaIds.of(Reference.MOD_ID, "kuva_ghoulsaw"), KuvaIds.of(Reference.MOD_ID, "kuva_gui/kuva_ghoulsaw"));
        for (WeaponTrait trait : WeaponTrait.values()) {
            String name = trait.name().toLowerCase(Locale.ROOT);
            MODELS.put(KuvaIds.of(Reference.MOD_ID, name), KuvaIds.of(Reference.MOD_ID, "kuva_gui/" + name));
        }
    }

    private WeaponIcons() {
    }

    public static void registerModels(Consumer<ResourceLocation> register) {
        MODELS.values().forEach(register);
    }

    /** 有界面图标的武器，即要套 {@link pers.roinflam.kuvalich.client.renderer.MeleeModel} 的物品 id。 */
    public static Iterable<ResourceLocation> items() {
        return MODELS.keySet();
    }

    public static ResourceLocation texture(String name) {
        String folder = MODELS.containsKey(KuvaIds.of(Reference.MOD_ID, name)) ? "item/" : FOLDER;
        return KuvaIds.of(Reference.MOD_ID, "textures/" + folder + name + ".png");
    }

    /** 模型烘焙完以后取某件武器的界面图标；没有或加载失败返回 null，界面里照旧画主体。 */
    @Nullable
    public static IBakedModel icon(IRegistry<ModelResourceLocation, IBakedModel> registry, ResourceLocation item) {
        ResourceLocation id = MODELS.get(item);
        if (id == null) return null;
        IBakedModel icon = registry.getObject(new ModelResourceLocation(id, "inventory"));
        return icon == null || icon == registry.getObject(ModelBakery.MODEL_MISSING) ? null : icon;
    }
}
