package pers.roinflam.kuvalich.client.renderer;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.client.renderer.block.model.ItemOverrideList;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.World;
import org.apache.commons.lang3.tuple.Pair;

import javax.annotation.Nullable;
import javax.vecmath.Matrix4f;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 近战武器的物品模型外壳：界面里换成平面图标（{@link pers.roinflam.kuvalich.client.gui.WeaponIcons}），
 * 手持、地面、展示框里把活动分件并进主体（{@link MeleeParts}）。
 * <p>
 * 1.12.2 的画法是「取模型、套透视矩阵、再画」，所以靠 {@link #handlePerspective} 记下这次是哪种透视，
 * 靠物品覆写表记下持有者；{@link #getQuads} 在通用面列表末尾追加分件。
 * </p>
 */
public final class MeleeModel implements IBakedModel {
    private final IBakedModel base;
    @Nullable
    private final IBakedModel icon;
    @Nullable
    private final MeleeParts parts;
    private final ItemOverrideList overrides = new ItemOverrideList(Collections.emptyList()) {
        @Override
        public IBakedModel handleItemState(IBakedModel original, ItemStack stack, @Nullable World world,
                                           @Nullable EntityLivingBase entity) {
            MeleeParts.hold(entity);
            return MeleeModel.this;
        }
    };
    private TransformType context = TransformType.NONE;

    public MeleeModel(IBakedModel base, @Nullable IBakedModel icon, @Nullable MeleeParts parts) {
        this.base = base;
        this.icon = icon;
        this.parts = parts;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable IBlockState state, @Nullable EnumFacing side, long rand) {
        List<BakedQuad> own = base.getQuads(state, side, rand);
        if (side != null || parts == null || context == TransformType.GUI) return own;
        List<BakedQuad> extra = parts.quads(context);
        if (extra.isEmpty()) return own;
        List<BakedQuad> all = new ArrayList<>(own.size() + extra.size());
        all.addAll(own);
        all.addAll(extra);
        return all;
    }

    @Override
    public Pair<? extends IBakedModel, Matrix4f> handlePerspective(TransformType type) {
        if (type == TransformType.GUI && icon != null) {
            // 主体是方块式模型，界面里按立体光照画；平面图标要关掉光照才不会发暗
            GlStateManager.disableLighting();
            return icon.handlePerspective(type);
        }
        context = type;
        return Pair.of(this, base.handlePerspective(type).getRight());
    }

    @Override
    public boolean isAmbientOcclusion() {
        return base.isAmbientOcclusion();
    }

    @Override
    public boolean isGui3d() {
        return base.isGui3d();
    }

    @Override
    public boolean isBuiltInRenderer() {
        return base.isBuiltInRenderer();
    }

    @Override
    public TextureAtlasSprite getParticleTexture() {
        return base.getParticleTexture();
    }

    @Override
    public ItemCameraTransforms getItemCameraTransforms() {
        return base.getItemCameraTransforms();
    }

    @Override
    public ItemOverrideList getOverrides() {
        return overrides;
    }

    /** 主体模型套上透视后的矩阵（左手已镜像），和原版画物品前乘进 GL 的那个一致；没有显示变换时是单位矩阵。 */
    public static pers.roinflam.kuvalich.mc112.math.Matrix4f display(IBakedModel model, TransformType type, boolean left) {
        Matrix4f raw = model.handlePerspective(type).getRight();
        pers.roinflam.kuvalich.mc112.math.Matrix4f out = new pers.roinflam.kuvalich.mc112.math.Matrix4f();
        if (raw == null) return out;
        // vecmath 按行存、JOML 按列存；左手是绕 x 轴翻转的共轭（Forge 的 flipX），即行列恰有一个是 x 的元素变号
        float[] m = new float[16];
        for (int r = 0; r < 4; r++) {
            for (int c = 0; c < 4; c++) {
                float v = raw.getElement(r, c);
                m[c * 4 + r] = left && (r == 0) != (c == 0) ? -v : v;
            }
        }
        return out.set(m);
    }
}
