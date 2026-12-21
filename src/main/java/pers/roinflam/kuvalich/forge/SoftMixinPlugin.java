package pers.roinflam.kuvalich.forge;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 可以落空的那份注入配置（kuvalich.soft.mixins.json）的插件：注入完看每个处理方法在目标类里有没有被调到，
 * 没有就是注入点被别的模组改掉了，打一行日志说明退回了什么。只看不改。
 * <p>
 * 不能放进注入类所在的包：那个包里的类除注入类外一律不许加载。
 * </p>
 */
public final class SoftMixinPlugin implements IMixinConfigPlugin {

    private static final Logger LOGGER = LogManager.getLogger("kuvalich");
    private static final String HANDLER_PREFIX = "kuvalich$";
    private static final Map<String, String> FALLBACKS = new HashMap<>();

    static {
        FALLBACKS.put("MixinServerEntityReach", "服务端按原版距离判定打 / 点实体，实体攻击距离属性不生效");
        FALLBACKS.put("MixinPlayerListRemove", "下线时安魂界面改由下线事件处理");
        FALLBACKS.put("MixinEntityRendererReach", "客户端按原版 3 格选中实体，实体攻击距离属性不生效");
        FALLBACKS.put("MixinHumanoidModelMercy", "处决时玩家不摆处决姿势");
        FALLBACKS.put("MixinCameraMercy", "处决镜头只转角度、不移机位");
        FALLBACKS.put("MixinMeleeSlamInput", "空中点击照常普攻，发不出下坠重击");
        FALLBACKS.put("MixinMeleeStrike", "第一人称近战的伤害不跟着动作走，点击当场结算");
    }

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        try {
            ClassNode mixin = mixinInfo.getClassNode(0);
            for (MethodNode m : mixin.methods) {
                if (MixinProbe.ENABLED && m.name.startsWith(HANDLER_PREFIX) && isInjector(m)) {
                    String simple = mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1);
                    MixinProbe.status(simple + "." + m.name.substring(HANDLER_PREFIX.length()),
                            isCalled(targetClass, m.name) ? "挂上" : "没挂上，走退路");
                }
                if (m.name.startsWith(HANDLER_PREFIX) && isInjector(m) && !isCalled(targetClass, m.name)) {
                    String simple = mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1);
                    String fallback = FALLBACKS.get(simple);
                    LOGGER.warn("注入 {}.{} 没挂上 {}，{}", simple, m.name, targetClassName,
                            fallback == null ? "退回原版行为" : fallback);
                }
            }
        } catch (RuntimeException e) {
            LOGGER.warn("检查注入 {} 是否生效时出错", mixinClassName, e);
        }
    }

    private static boolean isInjector(MethodNode m) {
        return m.visibleAnnotations != null && !m.visibleAnnotations.isEmpty()
                || m.invisibleAnnotations != null && !m.invisibleAnnotations.isEmpty();
    }

    // 注入后处理方法会改名（带前缀、尾部保留原名），按尾部认
    private static boolean isCalled(ClassNode target, String handler) {
        String suffix = "$" + handler;
        for (MethodNode m : target.methods) {
            for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof MethodInsnNode call
                        && (call.name.equals(handler) || call.name.endsWith(suffix))) {
                    return true;
                }
            }
        }
        return false;
    }
}
