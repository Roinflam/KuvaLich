package pers.roinflam.kuvalich.capability;

import net.minecraft.util.EnumFacing;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * 把 {@link WarframeModules} 挂成玩家身上的 Forge 能力，存档键 {@code ForgeCaps."kuvalich:warframe_modules"}。
 */
public class WarframeModulesProvider implements ICapabilitySerializable<NBTTagCompound> {

    private final WarframeModules instance = new WarframeModules();

    // 外部老代码 new 的无参版本：没有玩家，存读时用不上 regs
    public WarframeModulesProvider() {
        this(null);
    }

    public WarframeModulesProvider(@Nullable EntityPlayer player) {
        instance.bindOwner(player);
    }

    @Override
    public boolean hasCapability(@Nonnull Capability<?> cap, @Nullable EnumFacing side) {
        return cap != null && cap == CapabilityRegistryHandler.WARFRAME_MODULES;
    }

    @Nullable
    @Override
    public <T> T getCapability(@Nonnull Capability<T> cap, @Nullable EnumFacing side) {
        return hasCapability(cap, side) ? CapabilityRegistryHandler.WARFRAME_MODULES.cast(instance) : null;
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
