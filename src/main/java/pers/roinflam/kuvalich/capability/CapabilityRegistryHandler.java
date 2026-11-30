package pers.roinflam.kuvalich.capability;

import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityInject;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.PlayerEvent;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.utils.Reference;

import javax.annotation.Nullable;

/**
 * Capability注册处理器
 * Capability Registry Handler
 *
 * 1.12.2：能力用 {@code @CapabilityInject} 拿、{@link CapabilityManager#register} 登记（存读由 Provider 自己做，
 * IStorage 只是登记时必须给）；旧玩家对象的能力不会失效，所以 Clone 里没有 revive / invalidate。
 *
 * 事件总线说明：
 * Event bus notes:
 * - registerCapabilities: 主类 preInit 里直接调
 * - attachCapabilities: 泛型事件，挂 Forge 总线，订阅在壳里（{@code ForgePlayerData.Events}），这里只是方法体
 * - onPlayerClone: 本模组总线，由主类手动登记
 */
public class CapabilityRegistryHandler {

    /**
     * 安魂卡片Capability
     * Requiem Card Capability
     */
    @CapabilityInject(RequiemCard.class)
    public static Capability<RequiemCard> REQUIEM_CARD = null;

    /**
     * 战甲模组Capability
     * Warframe Modules Capability
     */
    @CapabilityInject(WarframeModules.class)
    public static Capability<WarframeModules> WARFRAME_MODULES = null;

    // 预创建ResourceLocation，避免重复创建
    // Pre-create ResourceLocations to avoid repeated creation
    private static final ResourceLocation REQUIEM_CARD_ID =
            KuvaIds.of(Reference.MOD_ID, "requiem_card");
    private static final ResourceLocation WARFRAME_MODULES_ID =
            KuvaIds.of(Reference.MOD_ID, "warframe_modules");

    /**
     * 注册Capability
     * Register Capabilities
     */
    public static void registerCapabilities() {
        LogUtil.info("开始注册Capabilities...");

        // 注册RequiemCard
        CapabilityManager.INSTANCE.register(RequiemCard.class, new Capability.IStorage<RequiemCard>() {
            @Nullable
            @Override
            public NBTBase writeNBT(Capability<RequiemCard> capability, RequiemCard instance, EnumFacing side) {
                return instance.serializeNBT();
            }

            @Override
            public void readNBT(Capability<RequiemCard> capability, RequiemCard instance, EnumFacing side, NBTBase nbt) {
                if (nbt instanceof NBTTagCompound tag) {
                    instance.deserializeNBT(tag);
                }
            }
        }, RequiemCard::new);
        LogUtil.info("已注册 RequiemCard Capability");

        // 注册WarframeModules
        CapabilityManager.INSTANCE.register(WarframeModules.class, new Capability.IStorage<WarframeModules>() {
            @Nullable
            @Override
            public NBTBase writeNBT(Capability<WarframeModules> capability, WarframeModules instance, EnumFacing side) {
                return instance.serializeNBT();
            }

            @Override
            public void readNBT(Capability<WarframeModules> capability, WarframeModules instance, EnumFacing side, NBTBase nbt) {
                if (nbt instanceof NBTTagCompound tag) {
                    instance.deserializeNBT(tag);
                }
            }
        }, WarframeModules::new);
        LogUtil.info("已注册 WarframeModules Capability");

        LogUtil.info("Capabilities注册完成");
    }

    /**
     * 玩家克隆事件（死亡重生 / 维度传送等）
     * Player clone event (death respawn / dimension travel etc.)
     *
     * 用于在玩家实体重建后保留Capability数据
     * Used to preserve Capability data after player entity recreation
     *
     * 触发场景 / Triggered scenarios:
     * 1. 玩家死亡重生 (isWasDeath=true)
     * 2. 从末地返回主世界 (isWasDeath=false)
     * 3. 其他导致玩家实体重建的情况 (isWasDeath=false)
     *
     * 注意：所有场景都必须克隆数据！
     * Note: ALL scenarios must clone data!
     *
     * 修复说明（2025-01-14）：
     * Fix notes:
     * 1. 添加异常处理,确保克隆失败不会导致游戏崩溃
     *
     * 修复说明（2025-xx-xx）：
     * Fix notes:
     * 2. 移除isWasDeath()检查，修复从末地返回时数据丢失的bug
     *    Removed isWasDeath() check to fix data loss when returning from End
     */
    @SubscribeEvent(order = 2)
    public static void onPlayerClone(PlayerEvent.Clone event) {
        // 基础检查：确保是服务端的玩家实体
        // Basic checks: ensure it's a server-side player entity
        Entity entity = event.getEntity();
        if (entity == null || entity.world.isRemote || !(entity instanceof EntityPlayer)) {
            return;
        }

        // 修复：不再检查isWasDeath()，所有Clone事件都必须克隆数据
        // Fix: No longer check isWasDeath(), ALL Clone events must clone data
        // 原因：从末地返回时isWasDeath()=false，但玩家实体同样会被重建
        // Reason: isWasDeath()=false when returning from End, but player entity is still recreated

        EntityPlayer player = (EntityPlayer) entity;
        EntityPlayer original = event.getOriginal();

        LogUtil.debug("玩家 " + player.getName() + " 触发克隆事件"
                + (event.isWasDeath() ? "（死亡重生）" : "（维度传送等）")
                + "，开始克隆Capability数据");

        try {
            // 克隆RequiemCard数据（安魂卡片、谜语进度、没收物品等）
            // Clone RequiemCard data (requiem cards, riddle progress, confiscated items, etc.)
            RequiemCard newCard = player.getCapability(REQUIEM_CARD, null);
            RequiemCard oldCard = original.getCapability(REQUIEM_CARD, null);
            if (newCard != null && oldCard != null) {
                newCard.clone(oldCard);
            }

            // 克隆WarframeModules数据（战甲模组8个槽位）
            // Clone WarframeModules data (8 warframe module slots)
            WarframeModules newModules = player.getCapability(WARFRAME_MODULES, null);
            WarframeModules oldModules = original.getCapability(WARFRAME_MODULES, null);
            if (newModules != null && oldModules != null) {
                newModules.clone(oldModules);
            }

        } catch (Exception e) {
            // 捕获克隆过程中的任何异常,避免导致游戏崩溃
            // Catch any exceptions during cloning to avoid game crash
            LogUtil.error("克隆玩家Capability数据时出错: " + player.getName(), e);
        }
    }

    /**
     * 附加Capability到玩家实体
     * Attach Capabilities to player entity
     *
     * 由壳里的 Forge 总线订阅调过来
     */
    public static void attachCapabilities(AttachCapabilitiesEvent<Entity> event) {
        if (!(event.getObject() instanceof EntityPlayer player)) {
            return;
        }

        // 附加RequiemCard
        // Attach RequiemCard
        event.addCapability(REQUIEM_CARD_ID, new RequiemCardProvider(player));

        // 附加WarframeModules
        // Attach WarframeModules
        event.addCapability(WARFRAME_MODULES_ID, new WarframeModulesProvider(player));
    }
}