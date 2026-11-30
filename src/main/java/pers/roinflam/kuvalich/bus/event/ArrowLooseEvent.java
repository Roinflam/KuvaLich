package pers.roinflam.kuvalich.bus.event;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

/** Forge：ArrowLooseEvent；NeoForge 1.21.1：ArrowLooseEvent。取消则不射出。 */
public class ArrowLooseEvent extends PlayerEvent implements ICancellableEvent {

    private final ItemStack bow;
    private final World level;
    private final boolean hasAmmo;
    private int charge;

    public ArrowLooseEvent(EntityPlayer player, ItemStack bow, World level, int charge, boolean hasAmmo) {
        super(player);
        this.bow = bow;
        this.level = level;
        this.charge = charge;
        this.hasAmmo = hasAmmo;
    }

    public ItemStack getBow() {
        return bow;
    }

    public World getLevel() {
        return level;
    }

    public boolean hasAmmo() {
        return hasAmmo;
    }

    public int getCharge() {
        return charge;
    }

    public void setCharge(int charge) {
        this.charge = charge;
    }
}
