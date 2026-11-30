package pers.roinflam.kuvalich.init;

import net.minecraftforge.fml.common.event.FMLServerAboutToStartEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;
import pers.roinflam.kuvalich.mc112.util.ServerLifecycle;
import pers.roinflam.kuvalich.worldgen.KuvaLichBiomeModifier;

/**
 * 赤毒玄骸矿石生成的挂接
 * KuvaLich ore generation hookup
 *
 * <p>1.20.1 在这里登记群系修改器的序列化器，由数据包里的 JSON 启用，每次开服把矿加进各群系；
 * 1.12.2 改成登记一个世界生成器，开服时按配置烘一次放法，效果同样是「改配置要重启才生效」。</p>
 */
public class KuvaLichBiomeModifierSerializers {

    private static boolean registered;

    public static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;
        GameRegistry.registerWorldGenerator(KuvaLichBiomeModifier.INSTANCE, 0);
        ServerLifecycle.listen(FMLServerAboutToStartEvent.class, e -> KuvaLichBiomeModifier.INSTANCE.bake());
    }
}
