package pers.roinflam.kuvalich.client.fx;

import net.minecraft.client.resources.IResourceManagerReloadListener;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 自制粒子的提供者注册
 *
 * <p>注册的真正用处是让贴图进粒子图集、拿到贴图组（{@link KuvaSprites}）；提供者本身只给 {@code /particle} 命令调试用，
 * 演出里的粒子由脚本直接构造。</p>
 *
 * <p>1.12.2：没有粒子注册表和 {@code particles/<id>.json}，每种粒子的贴图列表写在这里（顺序同 1.20.1 的 json），
 * {@code /particle} 也认不了模组粒子，提供者不登记。图集由 {@link #reloadListener()} 在资源加载时拼。</p>
 */
public final class KuvaParticleProviders {

    private static final Map<KuvaParticles.Kind, List<String>> TEXTURES = new EnumMap<>(KuvaParticles.Kind.class);

    static {
        sprite(KuvaParticles.Kind.GLOW, "glow");
        sprite(KuvaParticles.Kind.SPARK, "spark");
        sprite(KuvaParticles.Kind.SHARD, "shard_0", "shard_1", "shard_2", "shard_3");
        sprite(KuvaParticles.Kind.RING, "ring");
        sprite(KuvaParticles.Kind.GLYPH,
                "sigil_khra", "sigil_jahu", "sigil_fass", "sigil_lohk", "sigil_netra", "sigil_vome", "sigil_xata",
                "sigil_ris", "sigil_unknown",
                "sigil_khra_wrong", "sigil_jahu_wrong", "sigil_fass_wrong", "sigil_lohk_wrong", "sigil_netra_wrong",
                "sigil_vome_wrong", "sigil_xata_wrong", "sigil_ris_wrong", "sigil_unknown_wrong");
        sprite(KuvaParticles.Kind.MOTE, "mote");
        sprite(KuvaParticles.Kind.MIST, "mist_0", "mist_1", "mist_2", "mist_3");
        sprite(KuvaParticles.Kind.HEX, "hex_0", "hex_1");
        sprite(KuvaParticles.Kind.DROP, "drop");
        sprite(KuvaParticles.Kind.SPLAT, "splat_0", "splat_1", "splat_2", "splat_3");
        sprite(KuvaParticles.Kind.BUBBLE, "bubble_0", "bubble_1", "bubble_2", "bubble_3");
    }

    private KuvaParticleProviders() {
    }

    /** 资源重载监听：登记时当场拼一次图集，之后每次资源重载再拼 */
    public static IResourceManagerReloadListener reloadListener() {
        return rm -> KuvaSprites.reload(rm, TEXTURES);
    }

    private static void sprite(KuvaParticles.Kind kind, String... textures) {
        TEXTURES.put(kind, Arrays.asList(textures));
    }
}
