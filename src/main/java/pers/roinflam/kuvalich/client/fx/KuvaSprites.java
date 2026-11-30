package pers.roinflam.kuvalich.client.fx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.utils.Reference;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * 每种自制粒子的贴图组，演出直接构造粒子时拿来用
 *
 * <p>1.12.2：没有粒子图集，贴图自己拼成一张 {@link #ATLAS}（最近邻、不做多级渐远，同 1.20.1 的粒子图集）。
 * 不放进方块图集：光尘 4×4、液滴 8×8 会把整张方块图集的多级渐远压到 2 级；也不另建 {@code TextureMap}，
 * 它会再发一遍贴图拼合事件，别的模组不分图集往里登记贴图就会拿错。</p>
 */
public final class KuvaSprites {

    public static final ResourceLocation ATLAS = KuvaIds.of(Reference.MOD_ID, "textures/atlas/kuva_particles.png");
    private static final int ATLAS_WIDTH = 512;

    private static final Map<KuvaParticles.Kind, SpriteSet> SETS = new EnumMap<>(KuvaParticles.Kind.class);

    private KuvaSprites() {
    }

    static void put(KuvaParticles.Kind kind, SpriteSet sprites) {
        SETS.put(kind, sprites);
    }

    /** 这种粒子的贴图组；资源还没加载完（或这种没有贴图）时返回 null */
    public static SpriteSet of(KuvaParticles.Kind kind) {
        return SETS.get(kind);
    }

    /** 读 {@code textures/particle/<名>.png}，按行排进一张图集再上传；资源重载时整张重来 */
    static void reload(IResourceManager resources, Map<KuvaParticles.Kind, List<String>> names) {
        SETS.clear();
        List<Entry> entries = new ArrayList<>();
        for (Map.Entry<KuvaParticles.Kind, List<String>> e : names.entrySet()) {
            for (String name : e.getValue()) {
                BufferedImage img = read(resources, name);
                if (img != null) {
                    entries.add(new Entry(e.getKey(), img));
                }
            }
        }
        // 按高度从大到小排成行，行高取这一行第一张的高
        List<Entry> byHeight = new ArrayList<>(entries);
        byHeight.sort((a, b) -> Integer.compare(b.img.getHeight(), a.img.getHeight()));
        int x = 0;
        int y = 0;
        int rowH = 0;
        for (Entry e : byHeight) {
            int w = e.img.getWidth();
            if (x + w > ATLAS_WIDTH) {
                x = 0;
                y += rowH;
                rowH = 0;
            }
            e.x = x;
            e.y = y;
            x += w;
            rowH = Math.max(rowH, e.img.getHeight());
        }
        int height = Integer.highestOneBit(Math.max(1, y + rowH));
        if (height < y + rowH) {
            height <<= 1;
        }

        BufferedImage atlas = new BufferedImage(ATLAS_WIDTH, height, BufferedImage.TYPE_INT_ARGB);
        Map<KuvaParticles.Kind, List<Sprite>> sprites = new EnumMap<>(KuvaParticles.Kind.class);
        for (Entry e : entries) {
            int w = e.img.getWidth();
            int h = e.img.getHeight();
            atlas.setRGB(e.x, e.y, w, h, e.img.getRGB(0, 0, w, h, null, 0, w), 0, w);
            sprites.computeIfAbsent(e.kind, k -> new ArrayList<>()).add(new Sprite(
                    e.x / (float) ATLAS_WIDTH, (e.x + w) / (float) ATLAS_WIDTH,
                    e.y / (float) height, (e.y + h) / (float) height));
        }

        Minecraft mc = Minecraft.getMinecraft();
        mc.getTextureManager().deleteTexture(ATLAS);
        mc.getTextureManager().loadTexture(ATLAS, new DynamicTexture(atlas));
        for (Map.Entry<KuvaParticles.Kind, List<Sprite>> e : sprites.entrySet()) {
            put(e.getKey(), new SpriteSet(e.getValue()));
        }
    }

    private static BufferedImage read(IResourceManager resources, String name) {
        ResourceLocation loc = KuvaIds.of(Reference.MOD_ID, "textures/particle/" + name + ".png");
        try (IResource res = resources.getResource(loc)) {
            return TextureUtil.readBufferedImage(res.getInputStream());
        } catch (Exception e) {
            LogUtil.error("粒子贴图 " + loc + " 读不出来", e);
            return null;
        }
    }

    private static final class Entry {
        final KuvaParticles.Kind kind;
        final BufferedImage img;
        int x;
        int y;

        Entry(KuvaParticles.Kind kind, BufferedImage img) {
            this.kind = kind;
            this.img = img;
        }
    }

    /** 图集里的一张贴图 */
    public static final class Sprite {
        private final float u0;
        private final float u1;
        private final float v0;
        private final float v1;

        Sprite(float u0, float u1, float v0, float v1) {
            this.u0 = u0;
            this.u1 = u1;
            this.v0 = v0;
            this.v1 = v1;
        }

        public float getU0() {
            return u0;
        }

        public float getU1() {
            return u1;
        }

        public float getV0() {
            return v0;
        }

        public float getV1() {
            return v1;
        }
    }

    /** 同 1.20.1 的 {@code SpriteSet}：按进度取一张、或随机取一张 */
    public static final class SpriteSet {
        private final List<Sprite> sprites;

        SpriteSet(List<Sprite> sprites) {
            this.sprites = sprites;
        }

        public Sprite get(int age, int lifetime) {
            return sprites.get(age * (sprites.size() - 1) / lifetime);
        }

        public Sprite get(Random random) {
            return sprites.get(random.nextInt(sprites.size()));
        }
    }
}
