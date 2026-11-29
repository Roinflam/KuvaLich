// 改写自卡利亚式附魔（CarianStyle）1.20.1 Fabric 版的 FabricEntityPersistentDataMixin，CC BY-NC-SA 4.0
package pers.roinflam.kuvalich.mixin;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pers.roinflam.kuvalich.data.KuvaEntityStore;

/**
 * 实体的自定义数据，同 1.20.1 Forge 的 {@code getPersistentData}：用到时才建，建过就随实体 NBT 存读，读档时没有这个键就保留现有的。
 * 实体换维度时原版存一份 NBT 让新实体读进去，数据跟着走；玩家重生不读旧玩家的 NBT，不跟着走。
 */
@Mixin(Entity.class)
public abstract class EntityDataMixin implements KuvaEntityStore {

    @Unique
    private static final String KUVALICH$DATA_KEY = "KuvaLichData";

    // 1.20.1 Forge 版从 ForgeData 里读的键只有这一个（死者的掉落归属，别的模组写）。两个加载器都不认 ForgeData，
    // 只在升级后第一次读档时还在
    @Unique
    private static final String KUVALICH$FORGE_DATA = "ForgeData";

    @Unique
    private static final String KUVALICH$LOOT_OWNER = "LootOwner";

    @Unique
    private CompoundTag kuvalich$entityData;

    @Override
    public CompoundTag kuvalich$entityData() {
        if (kuvalich$entityData == null) {
            kuvalich$entityData = new CompoundTag();
        }
        return kuvalich$entityData;
    }

    @Inject(method = "saveWithoutId", at = @At("HEAD"))
    private void kuvalich$saveEntityData(CompoundTag tag, CallbackInfoReturnable<CompoundTag> cir) {
        if (kuvalich$entityData != null) {
            tag.put(KUVALICH$DATA_KEY, kuvalich$entityData.copy());
        }
    }

    @Inject(method = "load", at = @At("HEAD"))
    private void kuvalich$loadEntityData(CompoundTag tag, CallbackInfo ci) {
        if (tag.contains(KUVALICH$DATA_KEY, Tag.TAG_COMPOUND)) {
            kuvalich$entityData = tag.getCompound(KUVALICH$DATA_KEY).copy();
            return;
        }
        CompoundTag forgeData = tag.getCompound(KUVALICH$FORGE_DATA);
        if (forgeData.hasUUID(KUVALICH$LOOT_OWNER)) {
            kuvalich$entityData().putUUID(KUVALICH$LOOT_OWNER, forgeData.getUUID(KUVALICH$LOOT_OWNER));
        }
    }
}
