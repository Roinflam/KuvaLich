// MixinGunShootContext.java
package pers.roinflam.kuvalich.mixin.tacz;

import com.tacz.guns.api.item.IGun;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pers.roinflam.kuvalich.compat.tacz.TaczGunEnhanceUtil;
import pers.roinflam.kuvalich.compat.tacz.WarframeTaczBridge;

/**
 * 注入 ModernKineticGunScriptAPI 的射击流程，管理射击期间的 ThreadLocal 状态。
 * <p>
 * 每一发开火前：检测满弹夹第一发 + 设置枪械伤害加成 + 设置玄骸强化乘数；这一发打完：清除。
 *
 * <h3>为什么要注入 shootOnce 里的 lambda（2026-09-25）</h3>
 * <p>TACZ 的 {@code shootOnce} 把「开一发」包成一个 lambda 交给 {@code CycleTaskHelper.addCycleTask}：
 * 第一发在 addCycleTask 里当场执行，<b>多连发（BURST）的后几发排进队列、在之后的服务端 tick 里执行</b>。
 * 原先只在 shootOnce 的 HEAD 设、RETURN 清，后几发执行时 ThreadLocal 早已清空 ——
 * 一轮点射只有第一发吃到枪械伤害和女皇之力（addCycleTask 先 {@code ticker.tick()} 一次再入队）。</p>
 * <p>现在每一发（这个 lambda）进门时按当前状态重新设置、出门时清除。满弹夹判定在进门时做，
 * 此时这一发还没扣弹，所以点射只有第一发满足「满弹夹」，与单发一致。
 * shootOnce 上的两处注入保留，第一发照旧由它们包住。</p>
 *
 * <h3>注入的是哪一个 lambda</h3>
 * <p>TACZ 1.2.0 把这一发拆成两层：外层 {@code lambda$shootOnce$3} 是交给 addCycleTask 的那个，
 * 里头经 {@code GunScriptGuard.run} 调内层 {@code lambda$shootOnce$2}（发 GunFireEvent、扣弹、生成子弹，返回 Boolean）。
 * 注在外层：内层有四个出口，外层只有一个；GunScriptGuard 判定脚本已失效、枪已换掉时根本不调内层，
 * 这时进门设、出门清照样配对。</p>
 * <p>javac 给 lambda 编号是全类共用、内层先于外层，TACZ 只要在前面多写一个 lambda 编号就会整体后移，
 * 所以 method 写死完整描述符，编号错位时是「0 处匹配」，不会落到热量那两个小 lambda 上。
 * require = 1：落空的话多连发只剩第一发有加成，这种错不该悄悄放过去，换 TACZ 版本后用 {@code javap -p}
 * 看 {@code ModernKineticGunScriptAPI} 重新核编号和形参表（1.1.7 是 $2、形参少 AttachmentCacheProperty 和一个 float）。</p>
 *
 * <h3>已知的小漏洞：异常路径不清除</h3>
 * <p>HEAD 设、RETURN 清之间没有 finally（{@code @Inject} 做不到）。GunScriptGuard 只接 Lua 脚本的 LuaError，
 * 别的异常（GunFireEvent 的别的监听、生成子弹时别的模组的事件）会穿出去，加成留在服务端主线程上，
 * 直到下一次任何人开枪在 HEAD 重置。这期间不经过 shootOnce 构造的 {@code EntityKineticBullet}（别的模组自己生成的子弹）会读到残留值。
 * 第一发的异常被 TACZ 的网包处理吞掉，服务器照常运行；后几发在 {@code CycleTaskHelper.tick} 里抛会直接进服务器 tick，
 * 谈不上残留。改 shootOnce 前的旧写法也一样，影响很小，暂不改结构。</p>
 */
@Mixin(targets = "com.tacz.guns.item.ModernKineticGunScriptAPI", remap = false)
public abstract class MixinGunShootContext {

    @Shadow
    private LivingEntity shooter;

    @Shadow
    private ItemStack itemStack;

    /**
     * TACZ 自己的「这把枪最多装多少发」。
     *
     * <p>不要自己去调 {@code AttachmentDataUtils.getAmmoCountWithAttachment}：别的模组
     *（比如别的模组的弹匣加成）是挂在<b>这个方法内部的调用点</b>上改容量的，
     * 绕过去算出来的是没算别人加成的数。满弹判定拿它当阈值，会从「只有第一发」
     * 变成「弹药量还很高时每一发都算第一发」，或者反过来永远判不到满弹。
     *
     * @return 这把枪当前的弹匣上限
     */
    @Shadow
    public abstract int getMaxAmmoCount();

    /**
     * shootOnce 方法头部：检测满弹夹射击 + 设置枪械伤害 + 设置玄骸强化乘数 ThreadLocal。
     */
    @Inject(method = "shootOnce", at = @At("HEAD"), require = 0)
    private void kuvalich$detectFirstBullet(boolean isAiming, CallbackInfo ci) {
        kuvalich$setupShot();
    }

    /**
     * 每一发开火前（含多连发排在后面 tick 里的那几发）重新设置射击期间的加成
     */
    @Inject(method = "lambda$shootOnce$3(ZLcom/tacz/guns/resource/modifier/AttachmentCacheProperty;ILcom/tacz/guns/resource/pojo/data/gun/GunData;Lcom/tacz/guns/resource/pojo/data/gun/BulletData;Lcom/tacz/guns/api/entity/IGunOperator;FFFIZ)Z", at = @At("HEAD"), require = 1)
    private void kuvalich$setupEachShot(CallbackInfoReturnable<Boolean> cir) {
        kuvalich$setupShot();
    }

    /**
     * 每一发打完就清掉，免得漏到同一 tick 里别的射手身上
     */
    @Inject(method = "lambda$shootOnce$3(ZLcom/tacz/guns/resource/modifier/AttachmentCacheProperty;ILcom/tacz/guns/resource/pojo/data/gun/GunData;Lcom/tacz/guns/resource/pojo/data/gun/BulletData;Lcom/tacz/guns/api/entity/IGunOperator;FFFIZ)Z", at = @At("RETURN"), require = 1)
    private void kuvalich$clearEachShot(CallbackInfoReturnable<Boolean> cir) {
        kuvalich$clearShot();
    }

    private void kuvalich$setupShot() {
        // 默认清除，确保每次射击重新判定
        WarframeTaczBridge.clearFirstBulletDamageBonus();
        WarframeTaczBridge.clearGunDamageBonus();
        WarframeTaczBridge.clearGunEnhanceMultiplier();

        if (itemStack == null || itemStack.isEmpty()) {
            return;
        }

        // ========== 玄骸强化乘数（不依赖开光，仅检查NBT） ==========
        // 独立于模组系统，任何带有 kuvalich_gun_enhance_count 标记的TACZ枪均可生效
        double enhanceMultiplier = TaczGunEnhanceUtil.getDamageMultiplier(itemStack);
        if (enhanceMultiplier != 1.0) {
            WarframeTaczBridge.setGunEnhanceMultiplier(enhanceMultiplier);
        }

        // ========== 满弹夹第一发检测 ==========
        float firstBulletMod = WarframeTaczBridge.getFirstBulletDamageMod(itemStack, shooter);
        if (firstBulletMod > 0f) {
            IGun iGun = IGun.getIGunOrNull(itemStack);
            if (iGun != null) {
                int currentAmmo = iGun.getCurrentAmmoCount(itemStack);
                int maxAmmo = getMaxAmmoCount();

                if (maxAmmo > 0 && currentAmmo >= maxAmmo) {
                    WarframeTaczBridge.setFirstBulletDamageBonus(firstBulletMod);
                }
            }
        }

        // ========== 枪械伤害加成（每次射击都生效） ==========
        float gunDamageMod = WarframeTaczBridge.getGunDamageMod(itemStack, shooter);
        if (gunDamageMod > 0f) {
            WarframeTaczBridge.setGunDamageBonus(gunDamageMod);
        }
    }

    /**
     * shootOnce 方法返回时清除所有 ThreadLocal，防止泄漏到后续射击。
     */
    @Inject(method = "shootOnce", at = @At("RETURN"), require = 0)
    private void kuvalich$clearShootFlags(boolean isAiming, CallbackInfo ci) {
        kuvalich$clearShot();
    }

    private static void kuvalich$clearShot() {
        WarframeTaczBridge.clearFirstBulletDamageBonus();
        WarframeTaczBridge.clearGunDamageBonus();
        WarframeTaczBridge.clearGunEnhanceMultiplier();
    }
}