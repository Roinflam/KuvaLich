package pers.roinflam.kuvalich.forge.platform;

import com.mojang.blaze3d.platform.InputConstants;
import pers.roinflam.kuvalich.mc112.gui.PoseStack;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.Minecraft;
import pers.roinflam.kuvalich.mc112.gui.Font;
import pers.roinflam.kuvalich.mc112.gui.GuiGraphics;
import net.minecraft.client.gui.screens.MenuScreens;
import pers.roinflam.kuvalich.mc112.gui.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.item.IItemPropertyGetter;
import pers.roinflam.kuvalich.mc112.text.Component;
import net.minecraft.util.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceProvider;
import pers.roinflam.kuvalich.mc112.gui.FormattedCharSequence;
import net.minecraft.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.inventory.Container;
import pers.roinflam.kuvalich.mc112.registry.MenuType;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.ForgeHooksClient;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.settings.IKeyConflictContext;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.common.MinecraftForge;
import pers.roinflam.kuvalich.platform.ClientPlatform;

import javax.annotation.Nullable;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

public final class ForgeClientPlatform implements ClientPlatform {

    // ForgeGui 两列高度的初值，拿不到 ForgeGui 时用它
    private static final int GUI_BASE_HEIGHT = 39;

    private DamageRendererHook damageRenderer;

    @Override
    public <M extends Container, U extends Screen & MenuAccess<M>> void registerMenuScreen(
            MenuType<? extends M> type, ScreenFactory<M, U> factory) {
        MenuScreens.register(type, factory::create);
    }

    @Override
    public <T extends Entity> void registerEntityRenderer(EntityType<? extends T> type, EntityRendererProvider<T> provider) {
        EntityRenderers.register(type, provider);
    }

    @Override
    public void registerItemProperty(Item item, ResourceLocation name, IItemPropertyGetter function) {
        ItemProperties.register(item, name, function);
    }

    @Override
    public KeyBinding keyMapping(KeyDef def) {
        IKeyConflictContext context = switch (def.scope()) {
            case IN_GAME -> KeyConflictContext.IN_GAME;
            case GUI -> KeyConflictContext.GUI;
            case IN_GAME_WHEN -> new ConditionalKeyContext(Objects.requireNonNull(def.activeWhen(),
                    "IN_GAME_WHEN 的按键要给条件：" + def.name()));
        };
        return new KeyBinding(def.name(), context, InputConstants.Type.KEYSYM, def.defaultKey(), def.category());
    }

    @Override
    public InputConstants.Key boundKey(KeyBinding key) {
        return key.getKey();
    }

    @Override
    public boolean isActiveAndMatches(KeyBinding key, InputConstants.Key input) {
        return key.isActiveAndMatches(input);
    }

    @Override
    public Object keyModifier(KeyBinding key) {
        return key.getKeyModifier();
    }

    @Override
    public int drainPresses(KeyBinding key) {
        int presses = 0;
        while (key.consumeClick()) {
            presses++;
        }
        return presses;
    }

    @Override
    public synchronized void hookDamageRenderer(Runnable clientTickEnd, Consumer<PoseStack> afterParticles) {
        if (damageRenderer != null) {
            throw new IllegalStateException("伤害数字已经接上了");
        }
        damageRenderer = new DamageRendererHook(clientTickEnd, afterParticles);
        MinecraftForge.EVENT_BUS.register(damageRenderer);
    }

    @Override
    public int drawString(GuiGraphics graphics, Font font, @Nullable String text, float x, float y, int color,
                          boolean shadow) {
        return graphics.drawString(font, text, x, y, color, shadow);
    }

    @Override
    public int drawString(GuiGraphics graphics, Font font, FormattedCharSequence text, float x, float y, int color,
                          boolean shadow) {
        return graphics.drawString(font, text, x, y, color, shadow);
    }

    @Override
    public ShaderInstance createShader(ResourceProvider resources, ResourceLocation name, VertexFormat format)
            throws IOException {
        return new ShaderInstance(resources, name, format);
    }

    @Override
    public int hudLeftHeight() {
        return Minecraft.getMinecraft().ingameGUI instanceof ForgeGui gui ? gui.leftHeight : GUI_BASE_HEIGHT;
    }

    @Override
    public int hudRightHeight() {
        return Minecraft.getMinecraft().ingameGUI instanceof ForgeGui gui ? gui.rightHeight : GUI_BASE_HEIGHT;
    }

    @Override
    public float guiFarPlane() {
        return ForgeHooksClient.getGuiFarPlane();
    }

    @Override
    public void renderItemTooltip(GuiGraphics graphics, Font font, List<Component> lines, Optional<TooltipComponent> image,
                                  ItemStack stack, int mouseX, int mouseY) {
        graphics.renderTooltip(font, lines, image, stack, mouseX, mouseY);
    }
}
