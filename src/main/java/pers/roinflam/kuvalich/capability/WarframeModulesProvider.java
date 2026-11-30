package pers.roinflam.kuvalich.capability;

import net.minecraft.util.EnumFacing;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.INBTSerializable;
import net.minecraftforge.common.util.LazyOptional;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * 把 {@link WarframeModules} 挂成玩家身上的 Forge 能力，存档键 {@code ForgeCaps."kuvalich:warframe_modules"}。
 */
public class WarframeModulesProvider implements ICapabilityProvider, INBTSerializable<NBTTagCompound> {

    private final WarframeModules instance = new WarframeModules();
    private final LazyOptional<WarframeModules> optional = LazyOptional.of(() -> instance);

    // 外部老代码 new 的无参版本：没有玩家，存读时用不上 regs
    public WarframeModulesProvider() {
        this(null);
    }

    public WarframeModulesProvider(@Nullable EntityPlayer player) {
        instance.bindOwner(player);
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable EnumFacing side) {
        return CapabilityRegistryHandler.WARFRAME_MODULES.orEmpty(cap, optional);
    }

    @Override
    public NBTTagCompound serializeNBT() {
        return instance.serializeNBT();
    }

    @Override
    public void deserializeNBT(NBTTagCompound nbt) {
        instance.deserializeNBT(nbt);
    }
}
