package pers.roinflam.kuvalich.compat.tacz;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

// 测试服默认不带 TaCZ；把 TaCZ jar 放进 run-gametest/mods 后才登记枪包这一组
@EventBusSubscriber(modid = "kuvalich", bus = EventBusSubscriber.Bus.MOD)
public final class KuvaPackRegistrar {
    private KuvaPackRegistrar() {
    }

    @SubscribeEvent
    public static void onRegister(RegisterGameTestsEvent event) {
        if (ModList.get().isLoaded("tacz")) event.register(KuvaPackTests.class);
    }
}
