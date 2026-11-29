package pers.roinflam.kuvalich.mixin.logic.data;

import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.capability.RequiemCard;
import pers.roinflam.kuvalich.capability.WarframeModules;
import pers.roinflam.kuvalich.fabric.platform.KuvaPlayerStore;

/**
 * 玩家身上的安魂卡、战甲模组和死亡后保留的那棵数据，存在玩家 NBT 的 {@code KuvaLich} 键下：
 * {@code requiem_card}、{@code warframe_modules} 两棵和 Forge 的 {@code ForgeCaps} 下对应的子树一样，
 * {@code persisted} 和 Forge 的 {@code ForgeData.PlayerPersisted} 一样（写过才有）。
 * <p>
 * 两份数据和 Forge 挂能力一样，建玩家对象时就建好，客户端的玩家也有。读档时哪个键在才读哪个，不在就保留默认值，
 * 和 Forge 读能力的规矩相同。
 * </p>
 */
@Mixin(Player.class)
public abstract class PlayerDataMixin implements KuvaPlayerStore {

    @Unique
    private static final String KUVALICH$ROOT = "KuvaLich";

    @Unique
    private final RequiemCard kuvalich$card = new RequiemCard();

    @Unique
    private final WarframeModules kuvalich$modules = new WarframeModules();

    @Unique
    @Nullable
    private CompoundTag kuvalich$persisted;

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
    public int kuvalich$dataOverride() {
        return kuvalich$dataOverride;
    }

    @Override
    public void kuvalich$setDataOverride(int override) {
        kuvalich$dataOverride = override;
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void kuvalich$saveData(CompoundTag tag, CallbackInfo ci) {
        CompoundTag root = new CompoundTag();
        RegistryAccess regs = ((Player) (Object) this).level().registryAccess();
        root.put("requiem_card", kuvalich$card.serializeNBT(regs));
        root.put("warframe_modules", kuvalich$modules.serializeNBT(regs));
        if (kuvalich$persisted != null) {
            root.put("persisted", kuvalich$persisted.copy());
        }
        tag.put(KUVALICH$ROOT, root);
    }

    // Forge 在子类读自己的字段之前就把能力读好了，这里放在开头
    @Inject(method = "readAdditionalSaveData", at = @At("HEAD"))
    private void kuvalich$loadData(CompoundTag tag, CallbackInfo ci) {
        if (!tag.contains(KUVALICH$ROOT, Tag.TAG_COMPOUND)) {
            return;
        }
        CompoundTag root = tag.getCompound(KUVALICH$ROOT);
        RegistryAccess regs = ((Player) (Object) this).level().registryAccess();
        if (root.contains("requiem_card", Tag.TAG_COMPOUND)) {
            kuvalich$card.deserializeNBT(regs, root.getCompound("requiem_card"));
        }
        if (root.contains("warframe_modules", Tag.TAG_COMPOUND)) {
            kuvalich$modules.deserializeNBT(regs, root.getCompound("warframe_modules"));
        }
        if (root.contains("persisted", Tag.TAG_COMPOUND)) {
            kuvalich$persisted = root.getCompound("persisted");
        }
    }
}
