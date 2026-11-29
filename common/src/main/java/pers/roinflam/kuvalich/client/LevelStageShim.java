package pers.roinflam.kuvalich.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import pers.roinflam.kuvalich.bus.EventStage;

/**
 * 世界渲染阶段事件发给本模组监听之前、之后要套的一层。
 *
 * <p>1.21.1 把相机旋转从阶段事件的 PoseStack 挪进了 {@code RenderSystem} 的模型视图矩阵，事件给的 PoseStack 是单位阵。
 * 这里把状态换回 1.20.1 粒子阶段那样：PoseStack 带相机旋转（{@link #poseStack}），模型视图暂时是单位阵
 * （{@link #dispatch}），监听的代码就不用逐个改。矩阵取平台事件给的那份，不取 {@code RenderSystem} 里此刻的：
 * 天空阶段发出时原版还没把旋转压进模型视图栈。</p>
 *
 * <p>监听别往原版共享缓冲 {@code renderBuffers().bufferSource()} 里写：留到垫片外才画的会被再转一次，
 * 在它上面 {@code getBuffer} 新类型还会把别的模组先写进去的东西在单位阵下冲掉。用 {@link #buffers()}，
 * 漏冲的在收尾时趁模型视图还是单位阵一并画掉。只在渲染线程用。</p>
 */
public final class LevelStageShim {

    private static final MultiBufferSource.BufferSource BUFFERS = MultiBufferSource.immediate(new ByteBufferBuilder(1 << 18));

    private LevelStageShim() {
    }

    /** 给监听的 PoseStack：一次平台事件建一个，同一事件分几档发时各档共用这一个 */
    public static PoseStack poseStack(Matrix4f modelView) {
        PoseStack ps = new PoseStack();
        ps.mulPose(modelView);
        return ps;
    }

    /**
     * 套着垫片跑一次分发。平台事件分几档发的，每档各套一次：档与档之间是别的模组的监听，
     * 它们看到的得是 1.21.1 原本的状态。
     */
    public static void dispatch(EventStage stage, Runnable post) {
        Matrix4fStack mv = RenderSystem.getModelViewStack();
        mv.pushMatrix();
        mv.identity();
        RenderSystem.applyModelViewMatrix();
        if (stage == EventStage.AFTER_PARTICLES) {
            // 1.21.1 的粒子类型只有 begin，加法粒子设的混合函数没处还原，粒子画完紧接着就是这个阶段
            RenderSystem.defaultBlendFunc();
        }
        try {
            post.run();
        } finally {
            try {
                BUFFERS.endBatch();
            } finally {
                mv.popMatrix();
                RenderSystem.applyModelViewMatrix();
            }
        }
    }

    /** 本模组世界阶段监听自己用的缓冲，不和原版、别的模组共用 */
    public static MultiBufferSource.BufferSource buffers() {
        return BUFFERS;
    }
}
