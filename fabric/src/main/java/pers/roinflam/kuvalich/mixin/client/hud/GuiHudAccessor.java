package pers.roinflam.kuvalich.mixin.client.hud;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.components.SubtitleOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// 原版 HUD 整段不画时要单独补画字幕，原版没有公开取法
@Mixin(Gui.class)
public interface GuiHudAccessor {

    @Accessor("subtitleOverlay")
    SubtitleOverlay kuvalich$subtitleOverlay();
}
