package pers.roinflam.kuvalich.capability;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.INBTSerializable;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 把 {@link RequiemCard} 挂成玩家身上的 Forge 能力，存档键 {@code ForgeCaps."kuvalich:requiem_card"}。
 */
public class RequiemCardProvider implements ICapabilityProvider, INBTSerializable<CompoundTag> {

    private final RequiemCard instance = new RequiemCard();
    private final LazyOptional<RequiemCard> optional = LazyOptional.of(() -> instance);

    // 外部老代码 new 的无参版本：没有玩家，存读时用不上 regs
    public RequiemCardProvider() {
        this(null);
    }

    public RequiemCardProvider(@Nullable Player player) {
        instance.bindOwner(player);
    }

    @NotNull
    @Override
    public <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        return CapabilityRegistryHandler.REQUIEM_CARD.orEmpty(cap, optional);
    }

    @Override
    public CompoundTag serializeNBT() {
        return instance.serializeNBT();
    }

    @Override
    public void deserializeNBT(CompoundTag nbt) {
        instance.deserializeNBT(nbt);
    }
}
