package pers.roinflam.kuvalich.network.packet;

import pers.roinflam.kuvalich.mc112.net.FriendlyByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import pers.roinflam.kuvalich.item.weapon.MeleeSlam;
import pers.roinflam.kuvalich.item.weapon.WeaponTrait;
import com.github.bsideup.jabel.Desugar;

/** 只核对按键时的武器。朝向、落差、落点和目标均取自服务端。 */
public @Desugar record MeleeSlamPacket(int weapon) {
    public static void encode(MeleeSlamPacket packet, FriendlyByteBuf buf) {
        buf.writeByte(packet.weapon);
    }

    public static MeleeSlamPacket decode(FriendlyByteBuf buf) {
        return new MeleeSlamPacket(buf.readUnsignedByte());
    }

    public static void handle(MeleeSlamPacket packet, EntityPlayerMP sender) {
        if (sender == null) return;
        WeaponTrait held = WeaponTrait.of(sender.getHeldItemMainhand().getItem());
        if (held != null && held.id == packet.weapon) MeleeSlam.start(sender);
    }
}
