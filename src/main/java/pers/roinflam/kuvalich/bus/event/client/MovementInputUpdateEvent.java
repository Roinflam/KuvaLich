package pers.roinflam.kuvalich.bus.event.client;

import net.minecraft.util.MovementInput;
import pers.roinflam.kuvalich.bus.Event;

// Forge: MovementInputUpdateEvent；NeoForge 1.21.1: MovementInputUpdateEvent
// 本地玩家 aiStep 里 Input#tick 读完按键之后，改 Input 的字段就改了这一 tick 的移动输入
public abstract class MovementInputUpdateEvent extends Event {

    public abstract MovementInput getInput();
}
