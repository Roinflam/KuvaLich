package pers.roinflam.kuvalich.forge;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.color.ItemColors;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.Item;
import net.minecraftforge.client.event.ColorHandlerEvent;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import pers.roinflam.kuvalich.client.KuvaClient;
import pers.roinflam.kuvalich.client.KuvaHudLayers;
import pers.roinflam.kuvalich.client.KuvaKeyMappings;
import pers.roinflam.kuvalich.client.network.KuvaClientPackets;
import pers.roinflam.kuvalich.config.KuvaConfigs;
import pers.roinflam.kuvalich.forge.forward.client.ClientForwarders;
import pers.roinflam.kuvalich.forge.forward.client.HudLayerHost;
import pers.roinflam.kuvalich.forge.platform.KuvaSpawnEggItem;
import pers.roinflam.kuvalich.mc112.command.client.ClientCommands;
import pers.roinflam.kuvalich.mc112.util.ServerLifecycle;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.Map;

/**
 * Forge 客户端入口：只在物理客户端由主类的预初始化调 {@link #init()}，专用服上不加载这个类。
 * 1.12.2 没有 MOD 总线的那些登记事件，按时机分开：预初始化里能做的当场做，其余挂到初始化和物品染色事件上。
 */
public final class ForgeClientEntry {

    private static boolean initialized;

    private ForgeClientEntry() {
    }

    public static synchronized void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        // 转发要赶在别的模组之前登记到 Forge 总线
        ClientForwarders.register();
        // 配置在预初始化里登记、之后才加载，这里设上就赶得上第一次加载
        KuvaConfigs.setClientListener((fileName, type) -> KuvaClient.onConfigEvent());
        KuvaClientPackets.register();
        HudLayerHost.install(KuvaHudLayers.all());
        ClientCommands.init();
        MinecraftForge.EVENT_BUS.register(ForgeClientEntry.class);
        ServerLifecycle.listen(FMLInitializationEvent.class, e -> onInit());
    }

    private static void onInit() {
        for (KeyBinding key : KuvaKeyMappings.all()) {
            ClientRegistry.registerKeyBinding(key);
        }
        Minecraft mc = Minecraft.getMinecraft();
        Map<String, RenderPlayer> skins = mc.getRenderManager().getSkinMap();
        for (Map.Entry<String, RenderPlayer> skin : skins.entrySet()) {
            RenderPlayer renderer = skin.getValue();
            KuvaClient.addPlayerLayers(renderer, "slim".equals(skin.getKey()), renderer::addLayer);
        }
        IResourceManager resources = mc.getResourceManager();
        if (resources instanceof IReloadableResourceManager) {
            IReloadableResourceManager reloadable = (IReloadableResourceManager) resources;
            // 1.12.2：登记时当场跑一次重载
            KuvaClient.reloadListeners((id, listener) -> reloadable.registerReloadListener(listener));
        }
        KuvaClient.setup();
        LogUtil.debug("赤毒玄骸模组客户端设置完成");
    }

    /** 物品染色表在预初始化和初始化之间建好，建好时发这个事件。 */
    @SubscribeEvent
    public static void onItemColors(ColorHandlerEvent.Item event) {
        ItemColors colors = event.getItemColors();
        KuvaClient.itemColors(colors::registerItemColorHandler);
        for (Item item : ForgeRegistries.ITEMS.getValuesCollection()) {
            if (item instanceof KuvaSpawnEggItem && item.getRegistryName() != null
                    && Reference.MOD_ID.equals(item.getRegistryName().getResourceDomain())) {
                KuvaSpawnEggItem egg = (KuvaSpawnEggItem) item;
                colors.registerItemColorHandler((stack, tintIndex) -> egg.getColor(tintIndex), egg);
            }
        }
    }

    @SubscribeEvent
    public static void onModelRegistry(ModelRegistryEvent event) {
        KuvaClient.itemModels();
    }
}
