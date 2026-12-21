package pers.roinflam.kuvalich.compat.tacz.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.GL11;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.Reference;

import java.io.IOException;

/** 图集下方六列四行，第一格同时是没有动画时的静态贴图。 */
public final class KuvaGunMaterials {
    static final KuvaGunMaterials ZARR = new KuvaGunMaterials("kuva_zarr");
    static final KuvaGunMaterials NUKOR = new KuvaGunMaterials("kuva_nukor");
    private static final int Y = 192;
    private static final int SIZE = 80;
    private final ResourceLocation location;
    private AbstractTexture target;
    private NativeImage atlas;
    private int burst;
    private int frame;

    private KuvaGunMaterials(String name) {
        location = KuvaIds.of(Reference.MOD_ID, "textures/gun/uv/" + name + ".png");
    }

    public static void clear() {
        ZARR.reset();
        NUKOR.reset();
    }

    private void reset() {
        if (atlas != null) atlas.close();
        atlas = null;
        target = null;
        burst = 0;
        frame = 0;
    }

    private void load(Minecraft mc, AbstractTexture texture) {
        if (atlas != null) atlas.close();
        atlas = null;
        target = texture;
        frame = 0;
        if (!(texture instanceof SimpleTexture)) return;
        try (var input = mc.getResourceManager().open(location)) {
            NativeImage image = NativeImage.read(input);
            // 老枪包和自定义材质没有布局标记，不能向它们写入动画帧。
            if (image.getWidth() == 512 && image.getHeight() == 512 && image.getPixelRGBA(0, Y - 1) == 0xff014c4b) {
                atlas = image;
            } else {
                image.close();
            }
        } catch (IOException ignored) {
            // 资源重载结束后再读。
        }
    }

    void fire() {
        burst = 4;
    }

    void update(Minecraft mc, int tick, boolean held) {
        if (!held && burst == 0 && frame < 20) return;
        AbstractTexture texture = mc.getTextureManager().getTexture(location, null);
        if (texture != target) load(mc, texture);
        int next = burst > 0 ? 24 - burst-- : Math.floorMod(tick, 20);
        if (atlas == null || frame == next) return;
        int bound = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int stride = GL11.glGetInteger(GL11.GL_UNPACK_ROW_LENGTH);
        int skip = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_PIXELS);
        int rows = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_ROWS);
        int alignment = GL11.glGetInteger(GL11.GL_UNPACK_ALIGNMENT);
        try {
            target.bind();
            atlas.upload(0, 0, Y, next % 6 * SIZE, Y + next / 6 * SIZE, SIZE, SIZE, false, false);
            frame = next;
        } finally {
            GlStateManager._pixelStore(GL11.GL_UNPACK_ROW_LENGTH, stride);
            GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_PIXELS, skip);
            GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_ROWS, rows);
            GlStateManager._pixelStore(GL11.GL_UNPACK_ALIGNMENT, alignment);
            GlStateManager._bindTexture(bound);
        }
    }
}
