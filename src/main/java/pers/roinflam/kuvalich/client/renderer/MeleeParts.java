package pers.roinflam.kuvalich.client.renderer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ModelBakery;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.Item;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.registry.IRegistry;
import pers.roinflam.kuvalich.client.motion.FirstPersonMelee;
import pers.roinflam.kuvalich.item.weapon.ArcaTitron;
import pers.roinflam.kuvalich.item.weapon.Caustacyst;
import pers.roinflam.kuvalich.item.weapon.KuvaGhoulsaw;
import pers.roinflam.kuvalich.item.weapon.KuvaShildeg;
import pers.roinflam.kuvalich.item.weapon.ReaperPrime;
import pers.roinflam.kuvalich.mc112.gui.PoseStack;
import pers.roinflam.kuvalich.mc112.math.Axis;
import pers.roinflam.kuvalich.mc112.math.Matrix3f;
import pers.roinflam.kuvalich.mc112.math.Matrix4f;
import pers.roinflam.kuvalich.mc112.math.Mth;
import pers.roinflam.kuvalich.mc112.math.Vector3f;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.Reference;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/**
 * 近战武器的活动部件。1.12.2 的物品模型是整块烘好的，这里把分件的四边形按当前姿态在 CPU 上变换后，
 * 并进主体模型的四边形列表里一起画（{@link MeleeModel}），附魔光效因此也跟着分件走。
 */
public enum MeleeParts {
    SAW("kuva_ghoulsaw_blade", "kuva_ghoulsaw_leaf_0", "kuva_ghoulsaw_leaf_1", "kuva_ghoulsaw_leaf_2"),
    REAPER("reaper_prime_orrery"),
    GILLS("caustacyst_mantle"),
    ROTOR("arca_titron_rotor"),
    SLEEVE("kuva_shildeg_sleeve");

    private static final EnumFacing[] SIDES = {null, EnumFacing.DOWN, EnumFacing.UP, EnumFacing.NORTH,
            EnumFacing.SOUTH, EnumFacing.WEST, EnumFacing.EAST};
    // 烘好的四边形每个顶点 7 个 int：坐标 3、颜色 1、贴图坐标 2、法线 1
    private static final int STRIDE = 7, NORMAL = 6;

    private final ResourceLocation[] models;
    private IBakedModel[] baked = new IBakedModel[0];
    private static EntityLivingBase holder;

    MeleeParts(String... names) {
        models = new ResourceLocation[names.length];
        for (int i = 0; i < names.length; i++) models[i] = KuvaIds.of(Reference.MOD_ID, names[i]);
    }

    public static void registerModels(Consumer<ResourceLocation> register) {
        for (MeleeParts set : values()) {
            for (ResourceLocation id : set.models) register.accept(id);
        }
    }

    /** 模型烘焙完以后从模型表里取分件。资源重载会换掉整张表，所以每次重新取。 */
    public static void bake(IRegistry<ModelResourceLocation, IBakedModel> registry) {
        IBakedModel missing = registry.getObject(ModelBakery.MODEL_MISSING);
        for (MeleeParts set : values()) {
            set.baked = new IBakedModel[set.models.length];
            for (int i = 0; i < set.models.length; i++) {
                IBakedModel model = registry.getObject(new ModelResourceLocation(set.models[i], "inventory"));
                set.baked[i] = model == missing ? null : model;
            }
        }
    }

    @Nullable
    public static MeleeParts of(Item item) {
        if (item instanceof KuvaGhoulsaw) return SAW;
        if (item instanceof ReaperPrime) return REAPER;
        if (item instanceof Caustacyst) return GILLS;
        if (item instanceof ArcaTitron) return ROTOR;
        if (item instanceof KuvaShildeg) return SLEEVE;
        return null;
    }

    public static void hold(@Nullable EntityLivingBase entity) {
        holder = entity;
    }

    static boolean firstPerson(TransformType context) {
        return context == TransformType.FIRST_PERSON_LEFT_HAND || context == TransformType.FIRST_PERSON_RIGHT_HAND;
    }

    public int size() {
        return models.length;
    }

    @Nullable
    public IBakedModel model(int index) {
        return index < baked.length ? baked[index] : null;
    }

    public float amount(TransformType context) {
        if (holder == null || context == TransformType.GROUND || context == TransformType.FIXED) return 0;
        Minecraft mc = Minecraft.getMinecraft();
        if (firstPerson(context) && holder == mc.player) return FirstPersonMelee.opening(holder);
        return Mth.sin(Mth.PI * holder.getSwingProgress(mc.getRenderPartialTicks()));
    }

    /** 当前姿态下所有分件的四边形，坐标和主体模型相同（方块单位，原点在模型角上）。 */
    public List<BakedQuad> quads(TransformType context) {
        float amount = amount(context);
        List<BakedQuad> out = new ArrayList<>();
        for (int i = 0; i < models.length; i++) {
            IBakedModel piece = model(i);
            if (piece == null) continue;
            PoseStack poses = new PoseStack();
            transform(i, context, amount, poses);
            Matrix4f pose = poses.last().pose();
            boolean still = isIdentity(pose);
            for (EnumFacing side : SIDES) {
                List<BakedQuad> source = piece.getQuads(null, side, 0L);
                if (still) out.addAll(source);
                else for (BakedQuad quad : source) out.add(moved(quad, pose, poses.last().normal()));
            }
        }
        return out.isEmpty() ? Collections.emptyList() : out;
    }

    public void transform(int index, TransformType context, float amount, PoseStack poses) {
        switch (this) {
            case REAPER -> pivot(poses, 6.87F, 17.26F, 8, Axis.ZP, 72 * amount);
            case GILLS -> pivot(poses, 8.5F, 22.25F, 8, Axis.ZP, 23 * amount);
            case ROTOR -> pivot(poses, 8, 17.06F, 8, Axis.XP, 100 * amount);
            case SLEEVE -> poses.translate(1.05F * amount / 16, 0, 0);
            case SAW -> {
                if (index == 0) {
                    if (firstPerson(context) && holder == Minecraft.getMinecraft().player) {
                        Matrix4f frame = FirstPersonMelee.itemFrame();
                        if (frame != null) GhoulsawBlade.seen(frame);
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

    private static boolean isIdentity(Matrix4f m) {
        return m.m00() == 1 && m.m11() == 1 && m.m22() == 1 && m.m33() == 1
                && m.m01() == 0 && m.m02() == 0 && m.m03() == 0 && m.m10() == 0 && m.m12() == 0 && m.m13() == 0
                && m.m20() == 0 && m.m21() == 0 && m.m23() == 0 && m.m30() == 0 && m.m31() == 0 && m.m32() == 0;
    }

    private static BakedQuad moved(BakedQuad quad, Matrix4f pose, Matrix3f normal) {
        if (!DefaultVertexFormats.ITEM.equals(quad.getFormat())) return quad;
        int[] data = quad.getVertexData().clone();
        Vector3f v = new Vector3f();
        for (int i = 0; i < 4; i++) {
            int at = i * STRIDE;
            v.set(Float.intBitsToFloat(data[at]), Float.intBitsToFloat(data[at + 1]), Float.intBitsToFloat(data[at + 2]));
            v.mulPosition(pose);
            data[at] = Float.floatToRawIntBits(v.x);
            data[at + 1] = Float.floatToRawIntBits(v.y);
            data[at + 2] = Float.floatToRawIntBits(v.z);
            int packed = data[at + NORMAL];
            v.set(((byte) packed) / 127F, ((byte) (packed >> 8)) / 127F, ((byte) (packed >> 16)) / 127F);
            v.mul(normal);
            if (v.lengthSquared() < 1.0E-6F) continue;
            v.normalize();
            data[at + NORMAL] = (packed & 0xFF000000) | (Math.round(v.x * 127) & 0xFF)
                    | (Math.round(v.y * 127) & 0xFF) << 8 | (Math.round(v.z * 127) & 0xFF) << 16;
        }
        return new BakedQuad(data, quad.getTintIndex(), quad.getFace(), quad.getSprite(),
                quad.shouldApplyDiffuseLighting(), quad.getFormat());
    }
}
