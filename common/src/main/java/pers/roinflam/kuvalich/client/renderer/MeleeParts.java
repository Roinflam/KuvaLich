package pers.roinflam.kuvalich.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import pers.roinflam.kuvalich.client.motion.FirstPersonMelee;
import pers.roinflam.kuvalich.item.weapon.ArcaTitron;
import pers.roinflam.kuvalich.item.weapon.Caustacyst;
import pers.roinflam.kuvalich.item.weapon.KuvaGhoulsaw;
import pers.roinflam.kuvalich.item.weapon.KuvaShildeg;
import pers.roinflam.kuvalich.item.weapon.ReaperPrime;
import pers.roinflam.kuvalich.mixin.client.KuvaIconModelAccessor;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.function.Consumer;

public enum MeleeParts {
    SAW("kuva_ghoulsaw_blade", "kuva_ghoulsaw_leaf_0", "kuva_ghoulsaw_leaf_1", "kuva_ghoulsaw_leaf_2"),
    REAPER("reaper_prime_orrery"),
    GILLS("caustacyst_mantle"),
    ROTOR("arca_titron_rotor"),
    SLEEVE("kuva_shildeg_sleeve");

    private final ResourceLocation[] models;
    private static LivingEntity holder;

    MeleeParts(String... names) {
        models = new ResourceLocation[names.length];
        for (int i = 0; i < names.length; i++) models[i] = KuvaIds.of(Reference.MOD_ID, "item/" + names[i]);
    }

    public static void registerModels(Consumer<ResourceLocation> register) {
        for (MeleeParts set : values()) {
            for (ResourceLocation id : set.models) register.accept(id);
        }
    }

    public static MeleeParts of(Item item) {
        if (item instanceof KuvaGhoulsaw) return SAW;
        if (item instanceof ReaperPrime) return REAPER;
        if (item instanceof Caustacyst) return GILLS;
        if (item instanceof ArcaTitron) return ROTOR;
        if (item instanceof KuvaShildeg) return SLEEVE;
        return null;
    }

    public static void hold(LivingEntity entity) {
        holder = entity;
    }

    public int size() {
        return models.length;
    }

    public BakedModel model(int index) {
        var manager = Minecraft.getInstance().getModelManager();
        BakedModel model = ((KuvaIconModelAccessor) manager).kuvalich$iconModels().get(models[index]);
        return model == manager.getMissingModel() ? null : model;
    }

    public float amount(ItemDisplayContext context) {
        if (holder == null || context == ItemDisplayContext.GROUND || context == ItemDisplayContext.FIXED) return 0;
        Minecraft mc = Minecraft.getInstance();
        if (context.firstPerson() && holder == mc.player) return FirstPersonMelee.opening(holder);
        return Mth.sin(Mth.PI * holder.getAttackAnim(mc.getFrameTime()));
    }

    public void transform(int index, ItemDisplayContext context, float amount, PoseStack poses) {
        switch (this) {
            case REAPER -> pivot(poses, 6.87F, 17.26F, 8, Axis.ZP, 72 * amount);
            case GILLS -> pivot(poses, 8.5F, 22.25F, 8, Axis.ZP, 23 * amount);
            case ROTOR -> pivot(poses, 8, 17.06F, 8, Axis.XP, 100 * amount);
            case SLEEVE -> poses.translate(1.05F * amount / 16, 0, 0);
            case SAW -> {
                if (index == 0) {
                    if (context.firstPerson() && holder == Minecraft.getInstance().player) {
                        GhoulsawBlade.seen(poses.last().pose());
                    }
                    pivot(poses, 16 * GhoulsawBlade.CENTER_X, 16 * GhoulsawBlade.CENTER_Y, 8, Axis.ZP,
                            GhoulsawBlade.angle(context, holder));
                } else {
                    int i = index - 1;
                    float spread = Mth.clamp((amount - .14F * i) / .72F, 0, 1);
                    pivot(poses, 7.75F, 17.25F + 1.75F * i, 10.75F, Axis.XP, -29 * spread);
                }
            }
        }
    }

    // 分件枢轴沿用物品模型的像素坐标。
    private static void pivot(PoseStack poses, float x, float y, float z, Axis axis, float angle) {
        if (angle == 0) return;
        poses.translate(x / 16, y / 16, z / 16);
        poses.mulPose(axis.rotationDegrees(angle));
        poses.translate(-x / 16, -y / 16, -z / 16);
    }
}
