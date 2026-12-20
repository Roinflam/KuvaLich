package pers.roinflam.kuvalich.compat.tacz;

import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

import java.util.List;
import java.util.Map;
import java.util.Set;

// 1.1.7 和 1.2.0 的同名方法签名不同；Mixin 找不到精确签名时会按方法名退而求其次，挂到另一版的方法上直接报错。
// 所以按版本拆开的 mixin 先看目标类里有没有对应签名，没有就不加载。
public class TaczMixinPlugin implements IMixinConfigPlugin {
    private static final String POST = "(Lnet/minecraftforge/client/event/InputEvent$MouseButton$Post;)V";
    private static final Map<String, String[]> NEEDS = Map.of(
            "MixinTwinAimEvent", new String[]{"onAimPress", POST},
            "MixinTwinAimKey", new String[]{"onAimPress", "()Z"},
            "MixinKuvaArmSourceBuffered", new String[]{"renderFirstPersonArm",
                    "(Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;ILnet/minecraft/client/renderer/MultiBufferSource;)V"},
            "MixinKuvaGunModelBuffered", new String[]{"render",
                    "(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/client/renderer/RenderType;IIFFFFLnet/minecraft/client/renderer/MultiBufferSource;)V"});

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        String[] need = NEEDS.get(mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1));
        if (need == null) return true;
        try {
            ClassNode node = MixinService.getService().getBytecodeProvider().getClassNode(targetClassName.replace('.', '/'));
            for (MethodNode method : node.methods) {
                if (method.name.equals(need[0]) && method.desc.equals(need[1])) return true;
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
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
    }
}
