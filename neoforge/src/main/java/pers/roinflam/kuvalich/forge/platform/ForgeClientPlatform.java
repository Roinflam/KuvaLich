package pers.roinflam.kuvalich.forge.platform;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.renderer.item.ItemPropertyFunction;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceProvider;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import pers.roinflam.kuvalich.platform.ClientPlatform;

import javax.annotation.Nullable;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

public final class ForgeClientPlatform implements ClientPlatform {

    private DamageRendererHook damageRenderer;

    @Nullable
    private static RegisterMenuScreensEvent menuScreens;

    /**
     * MenuScreens.register 在 1.21.1 是私有的，只能经登记事件写。这个事件在 Minecraft 构造期就发了，比客户端设置早，
     * 而菜单屏幕是在设置里登记的；事件的 register 直接写进 MenuScreens 那张表，留着它到设置时再用，落到的是同一张表。
     */
    public static void captureMenuScreens(RegisterMenuScreensEvent event) {
        menuScreens = event;
    }

    @Override
    public <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void registerMenuScreen(
            MenuType<? extends M> type, ScreenFactory<M, U> factory) {
        if (menuScreens == null) {
            throw new IllegalStateException("菜单屏幕登记事件还没发，登记不了：" + type);
        }
        menuScreens.register(type, factory::create);
    }

    @Override
    public <T extends Entity> void registerEntityRenderer(EntityType<? extends T> type, EntityRendererProvider<T> provider) {
        EntityRenderers.register(type, provider);
    }

    @Override
    public void registerItemProperty(Item item, ResourceLocation name, ItemPropertyFunction function) {
        ItemProperties.register(item, name, function);
    }

    @Override
    public KeyMapping keyMapping(KeyDef def) {
        IKeyConflictContext context = switch (def.scope()) {
            case IN_GAME -> KeyConflictContext.IN_GAME;
            case GUI -> KeyConflictContext.GUI;
            case IN_GAME_WHEN -> new ConditionalKeyContext(Objects.requireNonNull(def.activeWhen(),
                    "IN_GAME_WHEN 的按键要给条件：" + def.name()));
        };
        return new KeyMapping(def.name(), context, InputConstants.Type.KEYSYM, def.defaultKey(), def.category());
    }

    @Override
    public InputConstants.Key boundKey(KeyMapping key) {
        return key.getKey();
    }

    @Override
    public boolean isActiveAndMatches(KeyMapping key, InputConstants.Key input) {
        return key.isActiveAndMatches(input);
    }

    @Override
    public Object keyModifier(KeyMapping key) {
        return key.getKeyModifier();
    }

    @Override
    public int drainPresses(KeyMapping key) {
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
        NeoForge.EVENT_BUS.register(damageRenderer);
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
        return Minecraft.getInstance().gui.leftHeight;
    }

    @Override
    public int hudRightHeight() {
        return Minecraft.getInstance().gui.rightHeight;
    }

    @Override
    public float guiFarPlane() {
        return ClientHooks.getGuiFarPlane();
    }

    @Override
    public BakedModel extraModel(ResourceLocation id) {
        return Minecraft.getInstance().getModelManager().getModel(ModelResourceLocation.standalone(id));
    }

    @Override
    public void renderItemTooltip(GuiGraphics graphics, Font font, List<Component> lines, Optional<TooltipComponent> image,
                                  ItemStack stack, int mouseX, int mouseY) {
        graphics.renderTooltip(font, lines, image, stack, mouseX, mouseY);
    }
}
