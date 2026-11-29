package pers.roinflam.kuvalich.mixin.client.hud;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.SubtitleOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

// 原版 HUD 整段不画时要单独补画字幕和聊天，原版没有公开取法
@Mixin(Gui.class)
public interface GuiHudAccessor {

    @Accessor("subtitleOverlay")
    SubtitleOverlay kuvalich$subtitleOverlay();

    @Invoker("renderChat")
    void kuvalich$renderChat(GuiGraphics graphics, DeltaTracker deltaTracker);
}
