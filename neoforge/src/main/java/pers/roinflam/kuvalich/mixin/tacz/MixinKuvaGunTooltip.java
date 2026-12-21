package pers.roinflam.kuvalich.mixin.tacz;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.client.tooltip.ClientGunTooltip;
import com.tacz.guns.config.sync.SyncConfig;
import com.tacz.guns.resource.index.CommonGunIndex;
import com.tacz.guns.util.AttachmentDataUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.compat.tacz.KuvaGunItems;
import pers.roinflam.kuvalich.compat.tacz.TaczGunEnhanceUtil;
import pers.roinflam.kuvalich.compat.tacz.WarframeTaczBridge;
import pers.roinflam.kuvalich.config.TooltipConfig;
import pers.roinflam.kuvalich.fx.KuvaCluster;
import pers.roinflam.kuvalich.fx.ZarrPattern;
import pers.roinflam.kuvalich.nemesis.KuvaArmory;
import pers.roinflam.kuvalich.nemesis.KuvaGun;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

@Mixin(value = ClientGunTooltip.class, remap = false)
public abstract class MixinKuvaGunTooltip {
    @Shadow @Final private ItemStack gun;
    @Shadow @Final private IGun iGun;
    @Shadow @Final private CommonGunIndex gunIndex;
    @Shadow private List<FormattedCharSequence> desc;
    @Shadow private MutableComponent damage;
    @Shadow private int maxWidth;

    // TaCZ 1.1.7-hotfix 没有经验曲线时仍会显示 0 (MAX)。hotfix2 已移除这个字段。
    @WrapOperation(method = "getText", require = 0, at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
            target = "Lcom/tacz/guns/client/tooltip/ClientGunTooltip;levelInfo:Lnet/minecraft/network/chat/MutableComponent;"))
    private void kuvalich$mode(ClientGunTooltip owner, MutableComponent line, Operation<Void> write) {
        var id = iGun.getGunId(gun);
        KuvaGun kind = KuvaGun.of(gun);
        if (kind != null && KuvaArmory.gunsEnabled()
                && line.getSiblings().stream().anyMatch(c -> "0 (MAX)".equals(c.getString()))) {
            boolean burst = iGun.getFireMode(gun) == FireMode.BURST;
            String mode = KuvaGunItems.NUKOR.equals(id) ? "beam" : KuvaGunItems.ZARR.equals(id)
                    ? burst ? "barrage" : "cannon"
                    : kind == KuvaGun.DRAKGOON ? burst ? "focus" : "scatter"
                    : kind.volley(gun) > 1 ? "volley"
                    : iGun.getFireMode(gun).name().toLowerCase(java.util.Locale.ROOT);
            line = Component.translatable("kuvalich.arsenal.mode." + mode).withStyle(ChatFormatting.GOLD);
        }
        write.call(owner, line);
    }

    @Inject(method = "getText", at = @At("TAIL"), require = 0)
    private void kuvalich$stats(CallbackInfo ci) {
        KuvaGun kind = KuvaGun.of(gun);
        if (kind == null || damage == null || !KuvaArmory.gunsEnabled()) return;
        var mc = Minecraft.getInstance();
        Font font = mc.font;
        var stats = WarframeTaczBridge.panel(gun, mc.player);
        var bullet = gunIndex.getBulletData();
        var blast = bullet.getExplosionData();
        int pellets = Math.max(1, bullet.getBulletAmount());
        boolean barrage = kind == KuvaGun.ZARR && iGun.getFireMode(gun) == FireMode.BURST;
        double count = (barrage ? 10 : pellets) * kind.volley(gun) * stats.multishot();
        String shots = kind == KuvaGun.KOHM ? kuvalich$n(count) + " → " + kuvalich$n(count * 12) : kuvalich$n(count);
        double mod = (1 + Math.max(0, WarframeTaczBridge.getGunDamageMod(gun, mc.player))) * stats.scale();
        double direct = AttachmentDataUtils.getDamageWithAttachment(gun, gunIndex.getGunData()) * mod / pellets;
        Component area = null;
        // 多重射击本身在模组面板「最终数值」里，这一行只放各枪特有的信息，没有就不显示。
        List<Component> extra = new ArrayList<>();
        if (kind == KuvaGun.NUKOR) {
            damage = Component.translatable("kuvalich.arsenal.beam", kuvalich$n(direct * .3), kuvalich$n(direct));
            extra.add(Component.translatable("kuvalich.arsenal.chain", 2, 9, 50)
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        } else if (blast != null && blast.isExplode() && !barrage) {
            double power = blast.getDamage() * SyncConfig.DAMAGE_BASE_MULTIPLIER.get()
                    * TaczGunEnhanceUtil.getDamageMultiplier(gun) * mod;
            float radius = blast.getRadius() * (1 + Math.max(0, WarframeTaczBridge.getBurstingRadiusMod(gun, mc.player)));
            damage = Component.translatable("kuvalich.arsenal.cannon", kuvalich$n(direct), kuvalich$n(power));
            if (kind.clusters()) {
                area = Component.translatable("kuvalich.arsenal.radius", kuvalich$n(radius),
                        KuvaCluster.COUNT, kuvalich$n(KuvaCluster.childDamage((float) power)),
                        kuvalich$n(KuvaCluster.childRadius(radius, kind == KuvaGun.BRAMMA))).withStyle(ChatFormatting.GOLD);
                extra.add(Component.translatable("kuvalich.arsenal.reach",
                        kuvalich$n(kind == KuvaGun.ZARR ? ZarrPattern.spread(0, radius) : KuvaCluster.spread(0, radius))).withStyle(ChatFormatting.GOLD));
            } else {
                area = Component.translatable("kuvalich.arsenal.blast", kuvalich$n(radius)).withStyle(ChatFormatting.GOLD);
            }
        } else {
            damage = Component.translatable("kuvalich.arsenal.barrage", kuvalich$n(direct), shots);
        }
        if (!barrage && kind.volley(gun) == 1 && iGun.getFireMode(gun) == FireMode.BURST) {
            int group = gunIndex.getGunData().getBurstData().getCount();
            if (group > 1) extra.add(Component.translatable(
                    "kuvalich.arsenal.mode.burst").append(" ×" + group).withStyle(ChatFormatting.GOLD));
        }
        damage.withStyle(ChatFormatting.AQUA);
        maxWidth = Math.max(maxWidth, font.width(damage));
        int width = Math.min(270, mc.getWindow().getGuiScaledWidth() - 36);
        List<FormattedCharSequence> lines = new ArrayList<>();
        if (desc != null && mc.getWindow().getGuiScaledHeight() >= 300) lines.addAll(desc);
        if (!TooltipConfig.PANEL.enabled.get()) {
            var critical = Component.translatable("item.module.criticalStrikeProbability").withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(" " + kuvalich$n(stats.critical() * 100) + "% ×" + kuvalich$n(stats.criticalDamage()))
                            .withStyle(ChatFormatting.YELLOW))
                    .append("   ").append(Component.translatable("item.module.triggerChance"))
                    .append(Component.literal(" " + kuvalich$n(stats.status() * 100) + "%").withStyle(ChatFormatting.AQUA));
            lines.addAll(font.split(critical, width));
        }
        if (!extra.isEmpty()) {
            MutableComponent row = Component.empty();
            for (int i = 0; i < extra.size(); i++) {
                if (i > 0) row.append(Component.literal("   "));
                row.append(extra.get(i));
            }
            lines.addAll(font.split(row, width));
        }
        if (area != null) lines.addAll(font.split(area, width));
        desc = lines;
        for (var line : lines) maxWidth = Math.max(maxWidth, font.width(line));
    }

    @Unique
    private static String kuvalich$n(double value) {
        if (!Double.isFinite(value)) return "–";
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
}
