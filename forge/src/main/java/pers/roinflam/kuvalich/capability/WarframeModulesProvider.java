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
 * 把 {@link WarframeModules} 挂成玩家身上的 Forge 能力，存档键 {@code ForgeCaps."kuvalich:warframe_modules"}。
 */
public class WarframeModulesProvider implements ICapabilityProvider, INBTSerializable<CompoundTag> {

    private final WarframeModules instance = new WarframeModules();
    private final Player player;
    private final LazyOptional<WarframeModules> optional = LazyOptional.of(() -> instance);

    public WarframeModulesProvider(Player player) {
        this.player = player;
    }

    @NotNull
    @Override
    public <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        return CapabilityRegistryHandler.WARFRAME_MODULES.orEmpty(cap, optional);
    }

    @Override
    public CompoundTag serializeNBT() {
        return instance.serializeNBT(player.level().registryAccess());
    }

    @Override
    public void deserializeNBT(CompoundTag nbt) {
        instance.deserializeNBT(player.level().registryAccess(), nbt);
    }
}
