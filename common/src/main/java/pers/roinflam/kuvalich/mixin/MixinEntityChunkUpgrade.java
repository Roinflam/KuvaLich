package pers.roinflam.kuvalich.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.logging.LogUtils;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.chunk.storage.SimpleRegionStorage;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import pers.roinflam.kuvalich.datafix.EntityChunkStandIn;

/**
 * 进游戏读实体区块（EntityStorage）和「优化世界」/ --forceUpgrade（WorldUpgrader）都走这个方法，
 * 在这里把本模组实体换成替身再交给原版修复器，同区块的别的实体才修得到。Mojmap 名，由 Mixin 重映射
 */
@Mixin(SimpleRegionStorage.class)
public abstract class MixinEntityChunkUpgrade {

    private static final Logger KUVALICH$LOGGER = LogUtils.getLogger();

    @Shadow
    @Final
    private DataFixTypes dataFixType;

    @WrapMethod(method = "upgradeChunkTag(Lnet/minecraft/nbt/CompoundTag;I)Lnet/minecraft/nbt/CompoundTag;")
    private CompoundTag kuvalich$standInModEntities(CompoundTag tag, int defaultVersion, Operation<CompoundTag> original) {
        if (this.dataFixType != DataFixTypes.ENTITY_CHUNK
                || NbtUtils.getDataVersion(tag, defaultVersion) >= SharedConstants.getCurrentVersion().getDataVersion().getVersion()
                || !EntityChunkStandIn.hasModEntities(tag)) {
            return original.call(tag, defaultVersion);
        }
        // 在副本上换，修复器中途抛异常时调用方手里的原始数据不受影响
        CompoundTag work = tag.copy();
        int hidden = EntityChunkStandIn.hide(work);
        CompoundTag fixed = original.call(work, defaultVersion);
        int restored = EntityChunkStandIn.restore(fixed);
        if (restored != hidden) {
            // 有替身没换回来就会变成真僵尸，宁可退回原版的做法（整块不修、原样留着）
            KUVALICH$LOGGER.error("实体区块升级：{} 只本模组实体换成了替身，修完只找回 {} 只，这个区块按原版方式处理", hidden, restored);
            return original.call(tag, defaultVersion);
        }
        // 原版这里不改 DataVersion，优化世界写回去的还是旧版本号，下次读区块会再修一遍；
        // 驴、骡、羊驼的箱子格号会被再减 2，前两格的东西就没了
        return NbtUtils.addCurrentDataVersion(fixed);
    }
}
