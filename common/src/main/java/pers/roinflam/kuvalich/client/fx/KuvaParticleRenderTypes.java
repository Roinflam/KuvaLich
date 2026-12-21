package pers.roinflam.kuvalich.client.fx;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureManager;
import org.joml.Matrix4fStack;
import pers.roinflam.kuvalich.bus.event.client.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * 自制粒子的两种渲染方式（原版的六种里没有加法混合）
 *
 * <ul>
 *   <li>{@link #ADDITIVE}：加法混合、不写深度，着色器 {@code kl_particle_add}（不按低透明度切掉、雾里熄灭而不是加雾色）。
 *       光点、火花、光环、印记都走它。</li>
 *   <li>{@link #SOFT}：普通透明混合、不写深度，着色器 {@code kl_particle_soft}（不切硬边）。雾和烟走它，
 *       雾团互相叠也不出硬边。</li>
 * </ul>
 *
 * <p>1.21.1 的粒子类型没有 {@code end}：粒子引擎画完会关混合、开深度写入，混合函数留着不管，
 * 由 {@code LevelStageShim} 在粒子阶段一开头还原。着色器 json 也不再带混合方式，混合全靠这里设。
 * 粒子引擎在每个类型 {@code begin} 之前设一次原版粒子着色器，我们在自己的 {@code begin} 里覆盖掉。</p>
 *
 * <p>同为自定义类型时，NeoForge 按对象的身份哈希排先后。暗的雾应该先画、亮的光叠在它上面才显得「发光」，
 * 所以建 {@link #SOFT} 时挑一个哈希比 {@link #ADDITIVE} 小的实例。</p>
 */
public final class KuvaParticleRenderTypes {

    private KuvaParticleRenderTypes() {
    }

    public static final ParticleRenderType ADDITIVE = new Additive();
    public static final ParticleRenderType SOFT = makeSoftBefore(ADDITIVE);

    private static final List<KuvaParticle> HELD_SOFT = new ArrayList<>();
    private static final List<KuvaParticle> HELD_ADDITIVE = new ArrayList<>();
    private static boolean holding;

    private static ParticleRenderType makeSoftBefore(ParticleRenderType other) {
        int target = System.identityHashCode(other);
        Soft s = new Soft();
        for (int i = 0; i < 64 && System.identityHashCode(s) >= target; i++) {
            s = new Soft();
        }
        return s;
    }

    private static BufferBuilder begin(Tesselator tesselator, ShaderInstance shader, boolean additive) {
        // 资源重载时着色器没建成：已经生成的粒子退回原版粒子着色器画完余下的寿命
        ShaderInstance sh = shader != null ? shader : GameRenderer.getParticleShader();
        RenderSystem.setShader(() -> sh);
        RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        if (additive) {
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        } else {
            RenderSystem.defaultBlendFunc();
        }
        return tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
    }

    // 光影模组可能一帧把同一类型画两遍，每次 begin 重记，只留最后一遍的
    private static void beginHold(List<KuvaParticle> held) {
        held.clear();
        holding = ShaderPackPass.active();
    }

    /** 开着光影包时先记下，返回 true */
    static boolean hold(KuvaParticle particle, ParticleRenderType type) {
        if (!holding || type != ADDITIVE && type != SOFT) {
            return false;
        }
        (type == SOFT ? HELD_SOFT : HELD_ADDITIVE).add(particle);
        return true;
    }

    static void drawHeld(RenderLevelStageEvent event) {
        if (HELD_SOFT.isEmpty() && HELD_ADDITIVE.isEmpty()) {
            return;
        }
        LightTexture light = Minecraft.getInstance().gameRenderer.lightTexture();
        Matrix4fStack mv = RenderSystem.getModelViewStack();
        mv.pushMatrix();
        mv.set(event.getPoseStack().last().pose());
        RenderSystem.applyModelViewMatrix();
        light.turnOnLightLayer();
        RenderSystem.enableDepthTest();
        try {
            drawHeld(HELD_SOFT, KuvaParticleShaders.soft(), false, event);
            drawHeld(HELD_ADDITIVE, KuvaParticleShaders.additive(), true, event);
        } finally {
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.depthMask(true);
            light.turnOffLightLayer();
            mv.popMatrix();
            RenderSystem.applyModelViewMatrix();
        }
    }

    private static void drawHeld(List<KuvaParticle> held, ShaderInstance shader, boolean additive,
                                 RenderLevelStageEvent event) {
        if (held.isEmpty()) {
            return;
        }
        BufferBuilder buffer = begin(Tesselator.getInstance(), shader, additive);
        for (KuvaParticle p : held) {
            p.draw(buffer, event.getCamera(), event.getPartialTick());
        }
        held.clear();
        MeshData mesh = buffer.build();
        if (mesh != null) {
            BufferUploader.drawWithShader(mesh);
        }
    }

    private static final class Additive implements ParticleRenderType {
        @Override
        public BufferBuilder begin(Tesselator tesselator, TextureManager textureManager) {
            beginHold(HELD_ADDITIVE);
            return KuvaParticleRenderTypes.begin(tesselator, KuvaParticleShaders.additive(), true);
        }

        @Override
        public String toString() {
            return "KUVALICH_PARTICLE_ADDITIVE";
        }
    }

    private static final class Soft implements ParticleRenderType {
        @Override
        public BufferBuilder begin(Tesselator tesselator, TextureManager textureManager) {
            beginHold(HELD_SOFT);
            return KuvaParticleRenderTypes.begin(tesselator, KuvaParticleShaders.soft(), false);
        }

        @Override
        public String toString() {
            return "KUVALICH_PARTICLE_SOFT";
        }
    }
}
