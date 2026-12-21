package pers.roinflam.kuvalich.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.item.ItemStack;
import org.lwjgl.opengl.GL11;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.EventPriority;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderFrameEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderPlayerEvent;
import pers.roinflam.kuvalich.item.weapon.WeaponTrait;

/** 背包界面里的人偶手上拿着近战武器时，模型比人偶框大，画的时候裁在框里。 */
@EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
public final class InventoryWeaponPreview {
    private static boolean clipping;

    private InventoryWeaponPreview() {
    }

    private static boolean hasLargeModel(ItemStack stack) {
        return !stack.isEmpty() && WeaponTrait.of(stack.getItem()) != null;
    }

    // 排在最后，别的监听取消了这次绘制就不会收到，也就不会开了裁剪却没有 Post
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void begin(RenderPlayerEvent.Pre event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (!(mc.currentScreen instanceof GuiInventory) || event.getEntity() != mc.player
                || GL11.glIsEnabled(GL11.GL_SCISSOR_TEST)
                || !hasLargeModel(mc.player.getHeldItemMainhand()) && !hasLargeModel(mc.player.getHeldItemOffhand())) {
            return;
        }
        // 原版人偶背景占 49×70。配方书展开时跟随容器的实际位置移动。
        GuiInventory screen = (GuiInventory) mc.currentScreen;
        int factor = new ScaledResolution(mc).getScaleFactor();
        int left = screen.getGuiLeft() + 26;
        int top = screen.getGuiTop() + 8;
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(left * factor, mc.displayHeight - (top + 70) * factor, 49 * factor, 70 * factor);
        clipping = true;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void end(RenderPlayerEvent.Post event) {
        stop();
    }

    @SubscribeEvent
    public static void endFrame(RenderFrameEvent.Post event) {
        stop();
    }

    private static void stop() {
        if (clipping) {
            clipping = false;
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
        }
    }
}
