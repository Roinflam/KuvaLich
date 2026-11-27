package pers.roinflam.kuvalich.mixin.logic.life;

import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MinecraftServer.class)
public interface MinecraftServerInvoker {

    @Invoker("haveTime")
    boolean kuvalich$haveTime();
}
