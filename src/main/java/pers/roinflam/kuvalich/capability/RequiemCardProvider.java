package pers.roinflam.kuvalich.capability;

import net.minecraft.util.EnumFacing;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * 把 {@link RequiemCard} 挂成玩家身上的 Forge 能力，存档键 {@code ForgeCaps."kuvalich:requiem_card"}。
 */
public class RequiemCardProvider implements ICapabilitySerializable<NBTTagCompound> {

    private final RequiemCard instance = new RequiemCard();

    // 外部老代码 new 的无参版本：没有玩家，存读时用不上 regs
    public RequiemCardProvider() {
        this(null);
    }

    public RequiemCardProvider(@Nullable EntityPlayer player) {
        instance.bindOwner(player);
    }

    @Override
    public boolean hasCapability(@Nonnull Capability<?> cap, @Nullable EnumFacing side) {
        return cap != null && cap == CapabilityRegistryHandler.REQUIEM_CARD;
    }

    @Nullable
    @Override
    public <T> T getCapability(@Nonnull Capability<T> cap, @Nullable EnumFacing side) {
        return hasCapability(cap, side) ? CapabilityRegistryHandler.REQUIEM_CARD.cast(instance) : null;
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
