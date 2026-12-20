package pers.roinflam.kuvalich.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.item.weapon.WeaponTrait;
import pers.roinflam.kuvalich.utils.KuvaItemData;

/** 两个目标方法都由原版 InventoryScreen 声明，使用 Mojmap 名并交给构建工具重映射。 */
@Mixin(InventoryScreen.class)
public abstract class MixinInventoryWeaponPreview {

    @Unique
    private boolean kuvalich$clippingPreview;

    @Unique
    private static boolean kuvalich$hasLargeModel(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (WeaponTrait.of(stack.getItem()) != null) return true;
        String id = KuvaItemData.getString(stack, "GunId", "");
        return "kuvalich:kuva_zarr".equals(id) || "kuvalich:kuva_nukor".equals(id);
    }

    // 背包被替换时可能没有原版人偶，跳过这种界面。
    @Inject(method = "renderBg", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/inventory/InventoryScreen;renderEntityInInventoryFollowsMouse("
                    + "Lnet/minecraft/client/gui/GuiGraphics;IIIFFLnet/minecraft/world/entity/LivingEntity;)V"))
    private void kuvalich$beginPreview(GuiGraphics g, float tick, int mouseX, int mouseY, CallbackInfo ci) {
        var player = Minecraft.getInstance().player;
        if (player == null || (!kuvalich$hasLargeModel(player.getMainHandItem())
                && !kuvalich$hasLargeModel(player.getOffhandItem()))) return;

        // 原版人偶背景占 49×70。配方书展开时跟随容器的实际位置移动。
        var screen = (ContainerScreenAccessor) (Object) this;
        int left = screen.kuvalich$leftPos() + 26;
        int top = screen.kuvalich$topPos() + 8;
        g.enableScissor(left, top, left + 49, top + 70);
        kuvalich$clippingPreview = true;
    }

    @Inject(method = "renderBg", at = @At("RETURN"))
    private void kuvalich$endPreview(GuiGraphics g, float tick, int mouseX, int mouseY, CallbackInfo ci) {
        if (kuvalich$clippingPreview) {
            kuvalich$clippingPreview = false;
            g.disableScissor();
        }
    }
}
