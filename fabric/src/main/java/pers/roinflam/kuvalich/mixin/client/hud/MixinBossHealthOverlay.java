package pers.roinflam.kuvalich.mixin.client.hud;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.BossEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import pers.roinflam.kuvalich.fabric.event.client.FabricHud;

/**
 * 每条 Boss 条的事件，对应 Forge 打进 {@code BossHealthOverlay#render} 循环里的那一处：取消就不画条和名字，
 * 下一条照样往下挪，挪多少由监听定。
 * <p>
 * 循环里局部变量 3 是当前条的 y，赋值两处：初值 12，和每条末尾的 {@code y += 10 + font.lineHeight}（STORE 第 2 处）。
 * </p>
 */
@Mixin(BossHealthOverlay.class)
public abstract class MixinBossHealthOverlay {

    @Shadow
    @Final
    private Minecraft minecraft;

    @WrapWithCondition(method = "render(Lnet/minecraft/client/gui/GuiGraphics;)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/BossHealthOverlay;drawBar(Lnet/minecraft/client/gui/GuiGraphics;IILnet/minecraft/world/BossEvent;)V"))
    private boolean kuvalich$bossBar(BossHealthOverlay self, GuiGraphics g, int x, int y, BossEvent boss) {
        return FabricHud.bossBar(g, (LerpingBossEvent) boss, y, kuvalich$increment());
    }

    @WrapOperation(method = "render(Lnet/minecraft/client/gui/GuiGraphics;)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)I"))
    private int kuvalich$bossName(GuiGraphics g, Font font, Component text, int x, int y, int color, Operation<Integer> original) {
        return FabricHud.bossNameVisible() ? original.call(g, font, text, x, y, color) : 0;
    }

    @ModifyVariable(method = "render(Lnet/minecraft/client/gui/GuiGraphics;)V", at = @At(value = "STORE", ordinal = 1), index = 3)
    private int kuvalich$bossNextY(int next) {
        return FabricHud.bossNextY(next, kuvalich$increment());
    }

    @Unique
    private int kuvalich$increment() {
        return 10 + minecraft.font.lineHeight;
    }
}
