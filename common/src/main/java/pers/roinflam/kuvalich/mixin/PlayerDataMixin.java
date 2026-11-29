package pers.roinflam.kuvalich.mixin;

import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.capability.RequiemCard;
import pers.roinflam.kuvalich.capability.WarframeModules;
import pers.roinflam.kuvalich.data.KuvaPlayerStore;
import pers.roinflam.kuvalich.data.PlayerDataIO;
import pers.roinflam.kuvalich.utils.LogUtil;

/**
 * 玩家身上的安魂卡、战甲模组、死亡后保留的那棵数据和读不出的旧条目，存在玩家 NBT 的 {@code KuvaLich} 键下，
 * 存读规则在 {@link PlayerDataIO}。两份数据建玩家对象时就建好，客户端的玩家也有；读档时哪块在才读哪块，不在就保留默认值。
 */
@Mixin(Player.class)
public abstract class PlayerDataMixin implements KuvaPlayerStore {

    @Unique
    private final RequiemCard kuvalich$card = new RequiemCard();

    @Unique
    private final WarframeModules kuvalich$modules = new WarframeModules();

    @Unique
    @Nullable
    private CompoundTag kuvalich$persisted;

    @Unique
    private ListTag kuvalich$legacy = new ListTag();

    @Unique
    @Nullable
    private CompoundTag kuvalich$legacyRaw;

    // 上一次读进来或写出去的整块：编码中途出错时写这份，不让这一块从档里消失（消失了下次读档就成了新玩家）
    @Unique
    @Nullable
    private CompoundTag kuvalich$lastRoot;

    @Unique
    private int kuvalich$dataOverride;

    // 字段初始化时拿 this 当玩家不稳，第一次取的时候再绑
    @Override
    public RequiemCard kuvalich$card() {
        kuvalich$card.bindOwner((Player) (Object) this);
        return kuvalich$card;
    }

    @Override
    public WarframeModules kuvalich$modules() {
        kuvalich$modules.bindOwner((Player) (Object) this);
        return kuvalich$modules;
    }

    @Override
    @Nullable
    public CompoundTag kuvalich$persisted() {
        return kuvalich$persisted;
    }

    @Override
    public void kuvalich$setPersisted(@Nullable CompoundTag persisted) {
        kuvalich$persisted = persisted;
    }

    @Override
    public ListTag kuvalich$legacy() {
        return kuvalich$legacy;
    }

    @Override
    public void kuvalich$setLegacy(ListTag legacy) {
        kuvalich$legacy = legacy == null ? new ListTag() : legacy;
    }

    @Override
    @Nullable
    public CompoundTag kuvalich$legacyRaw() {
        return kuvalich$legacyRaw;
    }

    @Override
    public void kuvalich$setLegacyRaw(@Nullable CompoundTag legacyRaw) {
        kuvalich$legacyRaw = legacyRaw;
    }

    @Override
    public int kuvalich$dataOverride() {
        return kuvalich$dataOverride;
    }

    @Override
    public void kuvalich$setDataOverride(int override) {
        kuvalich$dataOverride = override;
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void kuvalich$saveData(CompoundTag tag, CallbackInfo ci) {
        Player self = (Player) (Object) this;
        RegistryAccess regs = self.level().registryAccess();
        CompoundTag root;
        try {
            root = PlayerDataIO.write(kuvalich$card().serializeNBT(regs), kuvalich$modules().serializeNBT(regs),
                    kuvalich$persisted, kuvalich$legacy, kuvalich$legacyRaw);
        } catch (RuntimeException e) {
            if (kuvalich$lastRoot == null) {
                throw e;
            }
            LogUtil.error("存 " + self.getGameProfile().getName() + " 的模组数据出错，这次照上一次存的写", e);
            root = kuvalich$lastRoot.copy();
        }
        kuvalich$lastRoot = root;
        tag.put(PlayerDataIO.ROOT, root);
    }

    // 子类读自己的字段之前就读好（1.20.1 Forge 读能力的时机），这时注册表已经可用
    @Inject(method = "readAdditionalSaveData", at = @At("HEAD"))
    private void kuvalich$loadData(CompoundTag tag, CallbackInfo ci) {
        Player self = (Player) (Object) this;
        RegistryAccess regs = self.level().registryAccess();
        String who = self.getGameProfile().getName();
        PlayerDataIO.Parts parts = PlayerDataIO.read(tag, regs, who);
        try {
            if (parts.card() != null) {
                kuvalich$card().deserializeNBT(regs, parts.card());
            }
            if (parts.modules() != null) {
                kuvalich$modules().deserializeNBT(regs, parts.modules());
            }
        } catch (RuntimeException e) {
            LogUtil.error("读 " + who + " 的模组数据时抛了异常", e);
            parts = parts.failed(who, String.valueOf(e));
            kuvalich$card().clone(new RequiemCard());
            kuvalich$modules().clone(new WarframeModules());
        }
        kuvalich$persisted = parts.persisted();
        kuvalich$legacy = parts.legacy();
        kuvalich$legacyRaw = parts.legacyRaw();
        kuvalich$lastRoot = parts.card() != null && parts.modules() != null
                ? PlayerDataIO.write(parts.card(), parts.modules(), parts.persisted(), parts.legacy(), parts.legacyRaw())
                : null;
    }
}
