package pers.roinflam.kuvalich.client.fx;

import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import pers.roinflam.kuvalich.client.KuvaClient;
import pers.roinflam.kuvalich.init.KuvaLichParticles;

import java.util.function.Supplier;

/**
 * 自制粒子的提供者注册
 *
 * <p>注册的真正用处是让贴图进粒子图集、拿到贴图组（{@link KuvaSprites}）；提供者本身只给 {@code /particle} 命令调试用，
 * 演出里的粒子由脚本直接构造。</p>
 *
 * <p>注册了提供者的种类必须有贴图列表（{@code particles/<id>.json}），否则粒子引擎重载时会报错。
 * 11 种现在都有贴图（{@code tools/fx/make_particles.py} 生成）。</p>
 */
@OnlyIn(Dist.CLIENT)
public final class KuvaParticleProviders {

    private KuvaParticleProviders() {
    }

    public static void register(KuvaClient.ParticleSink sink) {
        sprite(sink, KuvaLichParticles.KL_GLOW, KuvaParticles.Kind.GLOW);
        sprite(sink, KuvaLichParticles.KL_SPARK, KuvaParticles.Kind.SPARK);
        sprite(sink, KuvaLichParticles.KL_SHARD, KuvaParticles.Kind.SHARD);
        sprite(sink, KuvaLichParticles.KL_RING, KuvaParticles.Kind.RING);
        sprite(sink, KuvaLichParticles.KL_GLYPH, KuvaParticles.Kind.GLYPH);
        sprite(sink, KuvaLichParticles.KL_MOTE, KuvaParticles.Kind.MOTE);
        sprite(sink, KuvaLichParticles.KL_MIST, KuvaParticles.Kind.MIST);
        sprite(sink, KuvaLichParticles.KL_HEX, KuvaParticles.Kind.HEX);
        sprite(sink, KuvaLichParticles.KL_DROP, KuvaParticles.Kind.DROP);
        sprite(sink, KuvaLichParticles.KL_SPLAT, KuvaParticles.Kind.SPLAT);
        sprite(sink, KuvaLichParticles.KL_BUBBLE, KuvaParticles.Kind.BUBBLE);
    }

    private static void sprite(KuvaClient.ParticleSink sink, Supplier<SimpleParticleType> type,
                               KuvaParticles.Kind kind) {
        sink.registerSpriteSet(type.get(), sprites -> {
            KuvaSprites.put(kind, sprites);
            return new KuvaParticle.Provider(sprites, kind);
        });
    }
}
