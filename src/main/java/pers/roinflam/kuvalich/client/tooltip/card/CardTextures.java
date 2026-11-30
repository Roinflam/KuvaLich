package pers.roinflam.kuvalich.client.tooltip.card;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.IResource;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.opengl.ContextCapabilities;
import org.lwjgl.opengl.EXTFramebufferObject;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;
import pers.roinflam.kuvalich.mc112.gui.RenderSystem;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.Reference;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import com.github.bsideup.jabel.Desugar;

/**
 * 展开卡的贴图路径、各段边框的偏移（{@code frames.json}），以及给缩小着画的贴图补多级渐远。
 */
final class CardTextures {

    private static final Logger LOGGER = LogManager.getLogger();
    private static final String DIR = "textures/gui/hover_card/";

    static final ResourceLocation SHADOW = rl("shadow.png");
    static final ResourceLocation PLATE_TOP = rl("plate_top.png");
    static final ResourceLocation PLATE_BOT = rl("plate_bot.png");
    static final ResourceLocation GLOW = rl("glow.png");
    static final ResourceLocation MOTE = rl("mote.png");
    static final ResourceLocation STAR = rl("star.png");
    static final ResourceLocation CYCLE = rl("cycle.png");
    static final ResourceLocation VEIL_VIGNETTE = rl("veil/vignette.png");
    static final ResourceLocation VEIL_LATTICE = rl("veil/lattice.png");
    static final ResourceLocation VEIL_SPARK = rl("veil/spark.png");

    /** 小卡一档边框：横向伸出 ex，上框、底托各自的纵向偏移和贴图大小 */
    @Desugar record Compact(int ex, int topOy, int botOy, int tw, int th, int bw, int bh) {
    }

    /** 大卡边框：按 ts 像素/单位烘的，el/et 伸出，up 是底托顶比 bt 高出的单位数 */
    @Desugar record Large(int el, int et, int fw, int up, int ts, int tw, int th, int bw, int bh) {
    }

    private static final Map<String, ResourceLocation> CACHE = new HashMap<>();
    private static final Set<Integer> MIPMAPPED = new HashSet<>();
    private static Map<String, Compact> compact;
    private static Map<String, Large> large;
    private static boolean loadFailed;
    /** 0 = 还没查，1 = GL 3.0，2 = EXT_framebuffer_object，-1 = 都没有 */
    private static int mipmapPath;

    private CardTextures() {
    }

    static ResourceLocation rl(String path) {
        return KuvaIds.of(Reference.MOD_ID, DIR + path);
    }

    static ResourceLocation cached(String path) {
        return CACHE.computeIfAbsent(path, CardTextures::rl);
    }

    static ResourceLocation compactTop(CardTier t, int wp) {
        return cached("frame/" + t.id + "/c" + wp + "_top.png");
    }

    static ResourceLocation compactBot(CardTier t, int wp) {
        return cached("frame/" + t.id + "/c" + wp + "_bot.png");
    }

    static ResourceLocation largeTop(CardTier t, boolean thin) {
        return cached("frame/" + t.id + (thin ? "/l_thin_top.png" : "/l_full_top.png"));
    }

    static ResourceLocation largeBot(CardTier t, boolean thin) {
        return cached("frame/" + t.id + (thin ? "/l_thin_bot.png" : "/l_full_bot.png"));
    }

    static ResourceLocation veil(CardTier t, String layer) {
        return cached("veil/" + t.veilId() + "/" + layer + ".png");
    }

    static ResourceLocation iconRing(CardModel m) {
        return cached("icon/ring_" + (m.warframe ? "warframe_" : "item_") + m.rarity + ".png");
    }

    static ResourceLocation iconCore(CardModel m) {
        return cached("icon/core_" + (m.warframe ? "warframe_" : "item_") + m.rarity + ".png");
    }

    static Compact compact(CardTier t, int wp) {
        ensureLoaded();
        return compact == null ? null : compact.get(t.id + "/" + wp);
    }

    static Large large(CardTier t, boolean thin) {
        ensureLoaded();
        return large == null ? null : large.get(t.id + (thin ? "/thin" : "/full"));
    }

    private static void ensureLoaded() {
        if (compact != null || loadFailed) {
            return;
        }
        try {
            Map<String, Compact> c = new HashMap<>();
            Map<String, Large> l = new HashMap<>();
            try (Reader reader = open(rl("frames.json"))) {
                JsonObject root = new JsonParser().parse(reader).getAsJsonObject();
                JsonObject cj = root.getAsJsonObject("compact");
                // 1.12.2 带的 Gson 2.8.0 没有 keySet()
                for (Map.Entry<String, JsonElement> te : cj.entrySet()) {
                    String tier = te.getKey();
                    for (Map.Entry<String, JsonElement> we : te.getValue().getAsJsonObject().entrySet()) {
                        String w = we.getKey();
                        JsonObject o = we.getValue().getAsJsonObject();
                        c.put(tier + "/" + w, new Compact(i(o, "ex"), i(o, "topOy"), i(o, "botOy"),
                                i(o, "tw"), i(o, "th"), i(o, "bw"), i(o, "bh")));
                    }
                }
                JsonObject lj = root.getAsJsonObject("large");
                for (Map.Entry<String, JsonElement> te : lj.entrySet()) {
                    String tier = te.getKey();
                    for (Map.Entry<String, JsonElement> ke : te.getValue().getAsJsonObject().entrySet()) {
                        String k = ke.getKey();
                        JsonObject o = ke.getValue().getAsJsonObject();
                        l.put(tier + "/" + k, new Large(i(o, "el"), i(o, "et"), i(o, "fw"), i(o, "up"), i(o, "ts"),
                                i(o, "tw"), i(o, "th"), i(o, "bw"), i(o, "bh")));
                    }
                }
            }
            compact = c;
            large = l;
        } catch (FileNotFoundException e) {
            loadFailed = true;
        } catch (Exception e) {
            LOGGER.warn("Failed to read hover card frame offsets", e);
            loadFailed = true;
        }
    }

    private static int i(JsonObject o, String k) {
        return o.get(k).getAsInt();
    }

    /**
     * 绑定贴图并设过滤方式。{@code smooth} 时用线性 + 多级渐远：原版贴图只有第 0 级，第一次用到时补生成。
     */
    static void bind(ResourceLocation tex, boolean smooth) {
        TextureManager tm = Minecraft.getMinecraft().getTextureManager();
        tm.bindTexture(tex);
        ITextureObject t = tm.getTexture(tex);
        int id = t.getGlTextureId();
        RenderSystem.setShaderTexture(0, id);
        RenderSystem.bindTexture(id);
        if (smooth && mipmapSupported()) {
            if (MIPMAPPED.add(id)) {
                RenderSystem.texParameter(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 4);
                RenderSystem.texParameter(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LOD, 4);
                generateMipmap();
            }
            RenderSystem.texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
            RenderSystem.texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        } else if (smooth) {
            RenderSystem.texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            RenderSystem.texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        } else {
            RenderSystem.texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            RenderSystem.texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        }
        RenderSystem.texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        RenderSystem.texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
    }

    // 1.12.2：要求的最低 GL 是 1.2，生成多级渐远得有 GL 3.0 或 EXT_framebuffer_object；都没有就只用线性过滤
    static boolean mipmapSupported() {
        if (mipmapPath == 0) {
            ContextCapabilities caps = GLContext.getCapabilities();
            mipmapPath = caps.OpenGL30 ? 1 : caps.GL_EXT_framebuffer_object ? 2 : -1;
        }
        return mipmapPath > 0;
    }

    /** 给当前绑定的贴图生成多级渐远，调之前先看 {@link #mipmapSupported()} */
    static void generateMipmap() {
        if (mipmapPath == 1) {
            GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
        } else if (mipmapPath == 2) {
            EXTFramebufferObject.glGenerateMipmapEXT(GL11.GL_TEXTURE_2D);
        }
    }

    // 1.12.2：资源管理器没有 Optional 的取法，缺文件抛 FileNotFoundException
    static Reader open(ResourceLocation loc) throws IOException {
        IResource res = Minecraft.getMinecraft().getResourceManager().getResource(loc);
        return new InputStreamReader(res.getInputStream(), StandardCharsets.UTF_8);
    }

    static boolean exists(ResourceLocation loc) {
        try {
            Minecraft.getMinecraft().getResourceManager().getResource(loc).close();
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    static void reset() {
        compact = null;
        large = null;
        loadFailed = false;
        MIPMAPPED.clear();
    }
}
