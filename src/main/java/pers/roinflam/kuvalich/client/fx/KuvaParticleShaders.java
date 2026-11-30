package pers.roinflam.kuvalich.client.fx;

import pers.roinflam.kuvalich.mc112.render.GlPreset;
import pers.roinflam.kuvalich.mc112.render.GlPresets;

/**
 * 特效用的三个自制着色器
 *
 * <ul>
 *   <li>{@code kl_particle_add}：加法粒子。原版 particle.fsh 会把 alpha &lt; 0.1 的片元丢掉，软边、拖尾、淡出的尾巴都会被切成实心硬边；
 *       这个不丢，雾里按距离把颜色乘到 0（加法下就是熄灭），不会在下界、水下往上加一层雾色。</li>
 *   <li>{@code kl_particle_soft}：雾、烟用的透明粒子，同样不丢片元，雾里正常混雾色。</li>
 *   <li>{@code kl_fx_add}：几何图元（位置 + 颜色）的加法着色器，写法同原版闪电。</li>
 * </ul>
 *
 * <p>1.12.2：三个都不写着色器，固定管线关掉 alpha 测试、雾色换黑就是同样的效果，所以总能画、从不为 null。
 * 返回的是顶替它的绘制状态，调用方原来判 {@code != null} 的地方照旧成立。</p>
 */
public final class KuvaParticleShaders {

    private KuvaParticleShaders() {
    }

    /** 加法粒子 */
    public static GlPreset additive() {
        return KuvaParticleRenderTypes.ADDITIVE.state();
    }

    /** 柔和透明粒子 */
    public static GlPreset soft() {
        return KuvaParticleRenderTypes.SOFT.state();
    }

    /** 几何图元的加法 */
    public static GlPreset geometry() {
        return GlPresets.FX_ADD.state();
    }
}
