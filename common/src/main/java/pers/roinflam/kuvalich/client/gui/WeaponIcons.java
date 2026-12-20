package pers.roinflam.kuvalich.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import pers.roinflam.kuvalich.base.item.AbstractKuvaWeapon;
import pers.roinflam.kuvalich.item.weapon.WeaponTrait;
import pers.roinflam.kuvalich.mixin.client.KuvaIconModelAccessor;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

public final class WeaponIcons {
    private static final String FOLDER = "item/kuva_gui/";
    private static final Map<ResourceLocation, ResourceLocation> MODELS = new HashMap<>();

    static {
        MODELS.put(KuvaIds.of(Reference.MOD_ID, "kuva_ghoulsaw"), KuvaIds.of(Reference.MOD_ID, FOLDER + "kuva_ghoulsaw"));
        for (WeaponTrait trait : WeaponTrait.values()) {
            String name = trait.name().toLowerCase(Locale.ROOT);
            MODELS.put(KuvaIds.of(Reference.MOD_ID, name), KuvaIds.of(Reference.MOD_ID, FOLDER + name));
        }
    }

    private WeaponIcons() {
    }

    public static void registerModels(Consumer<ResourceLocation> register) {
        MODELS.values().forEach(register);
    }

    public static ResourceLocation texture(String name) {
        String folder = MODELS.containsKey(KuvaIds.of(Reference.MOD_ID, name)) ? "item/" : FOLDER;
        return KuvaIds.of(Reference.MOD_ID, "textures/" + folder + name + ".png");
    }

    public static BakedModel inventoryModel(ItemStack stack, BakedModel original) {
        if (!(stack.getItem() instanceof AbstractKuvaWeapon)) return original;
        ResourceLocation id = MODELS.get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        if (id == null) return original;

        // 资源重载会替换整张模型表，不能缓存烘焙结果。
        ModelManager manager = Minecraft.getInstance().getModelManager();
        BakedModel icon = ((KuvaIconModelAccessor) manager).kuvalich$iconModels().get(id);
        return icon == null || icon == manager.getMissingModel() ? original : icon;
    }
}
