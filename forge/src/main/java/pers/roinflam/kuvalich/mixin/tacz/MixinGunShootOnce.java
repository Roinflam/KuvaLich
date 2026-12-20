// MixinGunShootOnce.java
package pers.roinflam.kuvalich.mixin.tacz;

import com.llamalad7.mixinextras.injector.ModifyReceiver;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pers.roinflam.kuvalich.compat.tacz.KuvaGunItems;
import pers.roinflam.kuvalich.compat.tacz.WarframeTaczBridge;
import pers.roinflam.kuvalich.compat.tacz.ZarrShell;
import pers.roinflam.kuvalich.utils.LogUtil;

import java.util.UUID;

/**
 * 注入 ModernKineticGunScriptAPI.shootOnce(boolean)，实现 Warframe 多重射击。
 * <p>
 * 弹丸数在 shootOnce 里只经过一次 {@code modifyProperty("bullet_amount", Integer.class, 基础数)}，
 * 这里挂在那个私有方法的返回处：入参是数据里的基础弹丸数（伤害按它均分），返回值已经过配件和枪包脚本
 * （寇恩逐发加弹丸、沙皇弹幕十枚、海克和夸塔克齐射四份），多重射击按返回值放大。
 * 不再按 shootOnce 字节码里的字符串常量切片定位，TaCZ 调整那段写法也不会失效；万一这个方法改名或改签名，
 * 第一次开枪时会在日志里报一次。
 */
@Mixin(targets = "com.tacz.guns.item.ModernKineticGunScriptAPI", remap = false)
public class MixinGunShootOnce {

    @Shadow
    private LivingEntity shooter;

    @Shadow
    private ItemStack itemStack;

    @Unique
    private static volatile boolean kuvalich$reported;

    /**
     * 本次扣扳机时 TACZ 的原始弹丸数（多重射击膨胀前）
     *
     * <p>多连发的后几发在之后的 tick 里执行（见 {@code MixinGunShootContext} 的说明），
     * 那时 ThreadLocal 里的原始弹丸数可能已被同一 tick 里别的射手覆盖 —— 例如步枪的第二发读到霰弹枪的 8，
     * {@code MixinBulletDamageSpread} 就会把伤害按 8 颗均分。所以记在这个实例上，每一发开火前恢复进 ThreadLocal。</p>
     */
    @Unique
    private int kuvalich$originalAmount;

    @Unique
    private boolean kuvalich$amountSeen;

    @Inject(method = "shootOnce", at = @At("HEAD"), require = 0)
    private void kuvalich$beginVolley(boolean consumeAmmo, CallbackInfo ci) {
        this.kuvalich$amountSeen = false;
    }

    /**
     * 多重射击按本次实际弹丸数缩放：整数部分必定多发，小数部分按概率再多一发。
     * 例：散弹 8 颗 + 100% → 16 颗；单发 + 50% → 一半概率 2 发；沙皇弹幕 10 枚 + 50% → 15 枚。
     */
    @Inject(method = "modifyProperty(Ljava/lang/String;Ljava/lang/Class;Ljava/lang/Object;)Ljava/lang/Object;",
            at = @At("RETURN"), cancellable = true, require = 0)
    private void kuvalich$bulletAmount(String id, Class<?> type, Object value, CallbackInfoReturnable<Object> cir) {
        if (!"bullet_amount".equals(id) || !(value instanceof Integer base)
                || !(cir.getReturnValue() instanceof Integer amount)) {
            return;
        }
        this.kuvalich$amountSeen = true;
        this.kuvalich$originalAmount = base;
        WarframeTaczBridge.setOriginalBulletAmount(base);
        if (itemStack == null || itemStack.isEmpty()) return;
        // 负值多重射击由 TaczCompatEventHandler 的 GunFireEvent 处理
        float bonus = WarframeTaczBridge.getMultishotMod(itemStack, shooter);
        if (bonus > 0f) {
            cir.setReturnValue(KuvaGunItems.projectiles(amount, bonus, Math.random()));
        }
    }

    // TaCZ 的一次发射循环共用首枚主炮的 UUID。同刻再次开火也不会沿用上一组。
    @ModifyReceiver(method = {
            "lambda$shootOnce$2(ZLcom/tacz/guns/resource/pojo/data/gun/GunData;ILcom/tacz/guns/resource/pojo/data/gun/BulletData;Lcom/tacz/guns/api/entity/IGunOperator;FFIZ)Z",
            "lambda$shootOnce$2(ZLcom/tacz/guns/resource/pojo/data/gun/GunData;ILcom/tacz/guns/resource/pojo/data/gun/BulletData;Lcom/tacz/guns/api/entity/IGunOperator;FFIZ)Ljava/lang/Boolean;",
            "lambda$shootOnce$2(ZLcom/tacz/guns/resource/modifier/AttachmentCacheProperty;ILcom/tacz/guns/resource/pojo/data/gun/GunData;Lcom/tacz/guns/resource/pojo/data/gun/BulletData;Lcom/tacz/guns/api/entity/IGunOperator;FFFIZ)Ljava/lang/Boolean;"
    }, at = @At(value = "INVOKE", target = "Lcom/tacz/guns/entity/EntityKineticBullet;applyShotgunDamageSpread(I)V"), require = 0)
    private EntityKineticBullet kuvalich$groupShells(EntityKineticBullet bullet, int count,
                                                    @Share("zarrVolley") LocalRef<UUID> volley,
                                                    @Share("zarrIndex") LocalIntRef index) {
        if (count > 1 && shooter instanceof ServerPlayer && KuvaGunItems.ZARR.equals(bullet.getGunId())
                && ((EntityKineticBulletAccessor) bullet).kuvalich$isExplosive()) {
            if (volley.get() == null) volley.set(bullet.getUUID());
            ((ZarrShell) bullet).kuvalich$setVolley(new ZarrShell.Salvo(volley.get(), index.get(), count));
            index.set(index.get() + 1);
        }
        return bullet;
    }

    @Inject(method = "shootOnce", at = @At("RETURN"), require = 0)
    private void kuvalich$finishVolley(boolean consumeAmmo, CallbackInfo ci) {
        WarframeTaczBridge.clearOriginalBulletAmount();
        // shootOnce 在没有配件缓存时直接返回，那种情况本来就不读弹丸数
        if (this.kuvalich$amountSeen || kuvalich$reported || shooter == null
                || IGunOperator.fromLivingEntity(shooter).getCacheProperty() == null) {
            return;
        }
        kuvalich$reported = true;
        LogUtil.warn("[TaczCompat] 没有拦到 TaCZ 的 bullet_amount 读取，多重射击和散弹伤害均分不会生效。"
                + "请核对当前 TaCZ 版本的 ModernKineticGunScriptAPI.modifyProperty(String, Class, Object)。");
    }

    /**
     * 每一发开火前恢复本次扣扳机的原始弹丸数（多连发的后几发也用自己这把枪的值）
     *
     * <p>method 写完整描述符的原因见 {@code MixinGunShootContext} 类注释：只写名字的话，TACZ 改版后
     * lambda 编号错位会让整个 mixin 应用失败（连多重射击也没了），或者注入落到热量 lambda 上提前清值。</p>
     */
    @Inject(method = {
            "lambda$shootOnce$2(ZLcom/tacz/guns/resource/pojo/data/gun/GunData;ILcom/tacz/guns/resource/pojo/data/gun/BulletData;Lcom/tacz/guns/api/entity/IGunOperator;FFIZ)Z",
            "lambda$shootOnce$2(ZLcom/tacz/guns/resource/pojo/data/gun/GunData;ILcom/tacz/guns/resource/pojo/data/gun/BulletData;Lcom/tacz/guns/api/entity/IGunOperator;FFIZ)Ljava/lang/Boolean;",
            "lambda$shootOnce$2(ZLcom/tacz/guns/resource/modifier/AttachmentCacheProperty;ILcom/tacz/guns/resource/pojo/data/gun/GunData;Lcom/tacz/guns/resource/pojo/data/gun/BulletData;Lcom/tacz/guns/api/entity/IGunOperator;FFFIZ)Ljava/lang/Boolean;"
    }, at = @At("HEAD"), require = 0)
    private void kuvalich$restoreOriginalAmount(CallbackInfoReturnable<Boolean> cir) {
        if (this.kuvalich$originalAmount > 0) {
            WarframeTaczBridge.setOriginalBulletAmount(this.kuvalich$originalAmount);
        }
    }

    /**
     * 这一发打完清掉，不让它留给同一 tick 里的别的射手
     */
    @Inject(method = {
            "lambda$shootOnce$2(ZLcom/tacz/guns/resource/pojo/data/gun/GunData;ILcom/tacz/guns/resource/pojo/data/gun/BulletData;Lcom/tacz/guns/api/entity/IGunOperator;FFIZ)Z",
            "lambda$shootOnce$2(ZLcom/tacz/guns/resource/pojo/data/gun/GunData;ILcom/tacz/guns/resource/pojo/data/gun/BulletData;Lcom/tacz/guns/api/entity/IGunOperator;FFIZ)Ljava/lang/Boolean;",
            "lambda$shootOnce$2(ZLcom/tacz/guns/resource/modifier/AttachmentCacheProperty;ILcom/tacz/guns/resource/pojo/data/gun/GunData;Lcom/tacz/guns/resource/pojo/data/gun/BulletData;Lcom/tacz/guns/api/entity/IGunOperator;FFFIZ)Ljava/lang/Boolean;"
    }, at = @At("RETURN"), require = 0)
    private void kuvalich$clearOriginalAmount(CallbackInfoReturnable<Boolean> cir) {
        WarframeTaczBridge.clearOriginalBulletAmount();
    }
}
