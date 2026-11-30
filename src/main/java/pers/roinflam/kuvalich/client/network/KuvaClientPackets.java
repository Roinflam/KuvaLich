package pers.roinflam.kuvalich.client.network;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import pers.roinflam.kuvalich.client.ClientPacketHandlers;
import pers.roinflam.kuvalich.client.RivenCycleClient;
import pers.roinflam.kuvalich.client.fx.KuvaFxClient;
import pers.roinflam.kuvalich.client.fx.script.ItemFx;
import pers.roinflam.kuvalich.client.gui.codex.CodexFeedback;
import pers.roinflam.kuvalich.client.gui.guide.GuideClientConfig;
import pers.roinflam.kuvalich.client.renderer.ElementDebuffTracker;
import pers.roinflam.kuvalich.client.renderer.damage.DamageRenderer;
import pers.roinflam.kuvalich.module.KillStackManager;
import pers.roinflam.kuvalich.module.warframe.WarframeModuleHandler;
import pers.roinflam.kuvalich.network.packet.CodexActionResultPacket;
import pers.roinflam.kuvalich.network.packet.DamagePacket;
import pers.roinflam.kuvalich.network.packet.DecryptionHudPacket;
import pers.roinflam.kuvalich.network.packet.ElementDebuffPacket;
import pers.roinflam.kuvalich.network.packet.EphemeraStatePacket;
import pers.roinflam.kuvalich.network.packet.GuideConfigSyncPacket;
import pers.roinflam.kuvalich.network.packet.KuvaCommPacket;
import pers.roinflam.kuvalich.network.packet.KuvaFxPacket;
import pers.roinflam.kuvalich.network.packet.LichArchivePacket;
import pers.roinflam.kuvalich.network.packet.LichStatePacket;
import pers.roinflam.kuvalich.network.packet.MercyChoiceOpenPacket;
import pers.roinflam.kuvalich.network.packet.ModuleDiscoveryPacket;
import pers.roinflam.kuvalich.network.packet.NoticePacket;
import pers.roinflam.kuvalich.network.packet.RivenCycleStatePacket;
import pers.roinflam.kuvalich.network.packet.WarframeModuleSyncPacket;
import pers.roinflam.kuvalich.platform.ClientPacketRoutes;
import pers.roinflam.kuvalich.utils.LogUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * 服务端发来的包到了客户端交给谁。客户端初始化时登记一次；平台的网络实现已经切到客户端主线程才调这些处理函数。
 */
public final class KuvaClientPackets {

    private KuvaClientPackets() {
    }

    public static void register() {
        ClientPacketRoutes.register(DamagePacket.class, KuvaClientPackets::onDamage);
        ClientPacketRoutes.register(ModuleDiscoveryPacket.class, KuvaClientPackets::onModuleDiscovery);
        ClientPacketRoutes.register(WarframeModuleSyncPacket.class, KuvaClientPackets::onWarframeModuleSync);
        ClientPacketRoutes.register(DecryptionHudPacket.class, ClientPacketHandlers::onDecryptionHud);
        ClientPacketRoutes.register(CodexActionResultPacket.class, KuvaClientPackets::onCodexActionResult);
        ClientPacketRoutes.register(GuideConfigSyncPacket.class, msg -> GuideClientConfig.accept(msg.values()));
        ClientPacketRoutes.register(KuvaFxPacket.class, KuvaFxClient::handle);
        ClientPacketRoutes.register(LichStatePacket.class, ClientPacketHandlers::onLichState);
        ClientPacketRoutes.register(LichArchivePacket.class, ClientPacketHandlers::onArchive);
        ClientPacketRoutes.register(KuvaCommPacket.class, ClientPacketHandlers::onComm);
        ClientPacketRoutes.register(NoticePacket.class, ClientPacketHandlers::onNotice);
        ClientPacketRoutes.register(RivenCycleStatePacket.class, msg -> RivenCycleClient.accept(msg.containerId(),
                msg.serial(), msg.candidates(), msg.paid(), msg.rolled(), msg.reason()));
        ClientPacketRoutes.register(MercyChoiceOpenPacket.class, ClientPacketHandlers::onMercyChoiceOpen);
        ClientPacketRoutes.register(EphemeraStatePacket.class, ClientPacketHandlers::onEphemeraState);

        ClientPacketRoutes.register(ElementDebuffPacket.class, KuvaClientPackets::onElementDebuff);
    }

    /** 数值非法（≤ 0、NaN、无穷大）或显示时长 ≤ 0 的包直接丢弃，不让一条坏包把合并槽位搞脏。 */
    private static void onDamage(DamagePacket packet) {
        if (Minecraft.getMinecraft().world == null) {
            return;
        }
        float amount = packet.amount();
        if (!(amount > 0F) || !Float.isFinite(amount) || packet.displayDuration() <= 0L) {
            return;
        }
        DamageRenderer.getInstance().addDamage(packet.entityId(), packet.mergeGroup(), amount,
                packet.colorCode(), packet.prefix(), packet.suffix(), packet.hitShield(), packet.position(),
                packet.displayDuration());
    }

    private static void onModuleDiscovery(ModuleDiscoveryPacket packet) {
        List<String> fresh = ModuleDiscoveryPacket.applyToClientCache(packet);
        for (String key : fresh) {
            CodexFeedback.push(key, CodexFeedback.Kind.UNLOCKED);
        }
        // 真有新模组时补一声提示（全量包不算，登录和背包扫描不会响）
        if (!fresh.isEmpty()) {
            ItemFx.onModuleDiscovered();
        }
    }

    private static void onWarframeModuleSync(WarframeModuleSyncPacket pkt) {
        List<ItemStack> validModules = new ArrayList<>();
        for (ItemStack stack : pkt.modules()) {
            if (stack != null && !stack.isEmpty()) {
                validModules.add(stack.copy());
            }
        }
        WarframeModuleHandler.onClientSyncReceived(validModules, pkt.killStacks());
        WarframeModuleHandler.onClientEphemeraReceived(pkt.ephemera().copy());

        EntityPlayerSP localPlayer = Minecraft.getMinecraft().player;
        if (localPlayer != null) {
            KillStackManager.onClientSyncReceived(localPlayer.getUniqueID(), pkt.weaponStacks());
        } else {
            LogUtil.debug("[叠层同步] 收到同步包时本地玩家为空，已跳过武器叠层镜像更新");
        }
    }

    private static void onCodexActionResult(CodexActionResultPacket msg) {
        CodexFeedback.Kind kind = switch (msg.result()) {
            case CodexActionResultPacket.INSTALLED -> CodexFeedback.Kind.INSTALLED;
            case CodexActionResultPacket.TAKEN -> CodexFeedback.Kind.TAKEN;
            default -> CodexFeedback.Kind.REJECTED;
        };
        CodexFeedback.push(msg.discoveryKey(), kind);
    }

    private static void onElementDebuff(ElementDebuffPacket msg) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null) {
            return;
        }
        Entity entity = mc.world.getEntityByID(msg.entityId());
        if (!(entity instanceof EntityLivingBase)) {
            return;
        }
        ElementDebuffTracker.apply(msg.entityId(), msg.element(), msg.durationTicks(), msg.amplifier());
    }
}
