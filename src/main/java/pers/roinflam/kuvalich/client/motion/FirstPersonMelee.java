package pers.roinflam.kuvalich.client.motion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.SoundCategory;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderFrameEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderHandEvent;
import pers.roinflam.kuvalich.bus.event.client.ViewportEvent;
import pers.roinflam.kuvalich.client.mercy.MercyClient;
import pers.roinflam.kuvalich.client.mercy.ParazonLayer;
import pers.roinflam.kuvalich.client.renderer.MeleeModel;
import pers.roinflam.kuvalich.client.sound.KuvaSoundPlayer;
import pers.roinflam.kuvalich.init.KuvaLichSounds;
import pers.roinflam.kuvalich.item.weapon.KuvaGhoulsaw;
import pers.roinflam.kuvalich.item.weapon.WeaponTrait;
import pers.roinflam.kuvalich.mc112.gui.PoseStack;
import pers.roinflam.kuvalich.mc112.math.Matrix4f;
import pers.roinflam.kuvalich.mc112.math.Quaternionf;
import pers.roinflam.kuvalich.mc112.math.Vector3f;
import pers.roinflam.kuvalich.mc112.render.MultiBufferSource;
import pers.roinflam.kuvalich.mc112.util.Reflect;

import javax.annotation.Nullable;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.nio.FloatBuffer;

@EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
public final class FirstPersonMelee {
    private static final float RAD = (float) (Math.PI / 180);
    private static final MeleeTrack TRACK = new MeleeTrack();
    // 手持物渲染器此刻要画的主手物品。换装备的过渡帧里它和手里的不是同一件。
    private static final Field MAIN_STACK = Reflect.field(ItemRenderer.class, "itemStackMainHand", "field_187467_d");
    private static final FloatBuffer VIEW = BufferUtils.createFloatBuffer(16);

    private static WeakReference<AbstractClientPlayer> owner = new WeakReference<>(null);
    private static int slot = -1;
    private static EnumHandSide arm;
    private static Item shown;
    private static boolean bothHands;
    private static int attackTick = Integer.MIN_VALUE;
    private static int contactTick, lastStage;
    private static WeakReference<EntityLivingBase> bitten = new WeakReference<>(null);
    @Nullable
    private static Matrix4f itemFrame;

    private FirstPersonMelee() {}

    @SubscribeEvent
    public static void beginFrame(RenderFrameEvent.Pre event) {
        bothHands = false;
    }

    private static MeleeMove moveOf(Item item, WeaponTrait trait) {
        return item instanceof KuvaGhoulsaw ? MeleeMove.KUVA_GHOULSAW : MeleeMove.valueOf(trait.name());
    }

    private static boolean firstPerson(Minecraft mc) {
        return mc.gameSettings.thirdPersonView == 0;
    }

    private static boolean select(AbstractClientPlayer player, Item item) {
        int selected = player.inventory.currentItem;
        EnumHandSide side = player.getPrimaryHand();
        if (owner.get() == player && slot == selected && arm == side && shown == item) return false;
        TRACK.reset();
        lastStage = 0;
        owner = new WeakReference<>(player);
        slot = selected;
        arm = side;
        shown = item;
        return true;
    }

    static void onSlam(WeaponTrait weapon, int stage) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player != null && mc.getRenderViewEntity() == mc.player && firstPerson(mc)) {
            Item item = mc.player.getHeldItemMainhand().getItem();
            select(mc.player, item);
            TRACK.onSlam(moveOf(item, weapon), mc.player.ticksExisted + (double) mc.getRenderPartialTicks(), stage);
        }
    }

    /** 放手动作跟随服务端已经确认的重击。蓄力不足或被打断只放下武器。 */
    public static void onHeavy(int entityId, int variant) {
        Minecraft mc = Minecraft.getMinecraft();
        var player = mc.player;
        if (player == null || player.getEntityId() != entityId || mc.getRenderViewEntity() != player
                || !firstPerson(mc)) return;
        WeaponTrait trait = WeaponTrait.byId(variant - WeaponTrait.HEAVY);
        Item item = player.getHeldItemMainhand().getItem();
        if (trait != null && WeaponTrait.of(item) == trait) {
            MeleeMove move = moveOf(item, trait);
            select(player, item);
            TRACK.release(move, player.ticksExisted + (double) mc.getRenderPartialTicks());
        }
    }

    /** 点在实体上的那一下交给动作去演。返回编号，0 表示眼下没有在演这件武器。 */
    static int press(EntityPlayerSP player, EntityLivingBase target, EntityLivingBase pending) {
        Minecraft mc = Minecraft.getMinecraft();
        Item item = player.getHeldItemMainhand().getItem();
        WeaponTrait trait = WeaponTrait.of(item);
        if (trait == null || owner.get() != player || shown != item || slot != player.inventory.currentItem
                || mc.getRenderViewEntity() != player || !firstPerson(mc)
                || player.isHandActive()) return 0;
        // 点击发生在这一 tick 的输入阶段，之后画出来的帧从下一个 tickCount 算起。
        boolean repeat = target == (pending == null ? bitten.get() : pending);
        return TRACK.press(moveOf(item, trait), player.ticksExisted + 1D, player.getCooldownPeriod(), repeat);
    }

    /** 按下攻击键的那一 tick。开门、按按钮、用方块也会让手挥一下，那些不算出手。 */
    public static void onAttackKey(EntityPlayerSP player) {
        if (player != null) attackTick = player.ticksExisted;
    }

    private static boolean attacking(AbstractClientPlayer player) {
        // 挥手从 -1 起每 tick 加一，倒推回去就是它开始的那一 tick。
        return Math.abs(player.ticksExisted - player.swingProgressInt - 1 - attackTick) <= 1;
    }

    // 只在第一人称时有效：切到第三人称后不再推进动作，留下的状态是旧的。
    public static boolean striking(EntityLivingBase entity) {
        Minecraft mc = Minecraft.getMinecraft();
        return entity != null && entity == owner.get() && mc.getRenderViewEntity() == entity
                && firstPerson(mc) && TRACK.striking();
    }

    static double strikeTime(int id) {
        return TRACK.strikeTime(id);
    }

    static void connect(int id, EntityLivingBase target) {
        if (!TRACK.connect(id)) return;
        bitten = new WeakReference<>(target);
        lastStage = TRACK.contactStage();
        contactTick = target.ticksExisted;
    }

    // 命中回包晚于下一次起手时，仍按刚才落在该目标上的段数取声。
    public static int soundStage(EntityLivingBase player, int targetId) {
        EntityLivingBase target = bitten.get();
        if (player != owner.get() || shown != player.getHeldItemMainhand().getItem()
                || target == null || target.getEntityId() != targetId || player.world != target.world) return 0;
        int age = target.ticksExisted - contactTick;
        return age >= 0 && age <= 10 ? lastStage : 0;
    }

    /** 锯盘咬在目标上的力度，0 到 1。和 striking 一样只在第一人称时有效。 */
    public static float biting(EntityLivingBase entity) {
        Minecraft mc = Minecraft.getMinecraft();
        if (entity == null || entity != owner.get() || mc.getRenderViewEntity() != entity
                || !firstPerson(mc)) return 0;
        return TRACK.bite(entity.ticksExisted + (double) mc.getRenderPartialTicks());
    }

    public static boolean sawDownstroke() {
        return TRACK.sawDownstroke();
    }

    public static boolean sawTarget(int entityId) {
        if (!(shown instanceof KuvaGhoulsaw)) return false;
        EntityLivingBase target = bitten.get();
        return target != null && target.getEntityId() == entityId && contactStage(Minecraft.getMinecraft().player) > 0;
    }

    public static float opening(EntityLivingBase entity) {
        return entity != null && entity == owner.get() && shown == entity.getHeldItemMainhand().getItem()
                ? TRACK.opening() : 0;
    }

    public static int contactStage(EntityLivingBase entity) {
        return striking(entity) && shown == entity.getHeldItemMainhand().getItem() ? TRACK.contactStage() : 0;
    }

    static EntityLivingBase bitten() {
        return bitten.get();
    }

    /** 画第一人称的锯时，主体模型坐标到视空间的矩阵；其余时候为 null。 */
    @Nullable
    public static Matrix4f itemFrame() {
        return itemFrame;
    }

    // 原版在转视角之前发这个事件，往模型视图矩阵上乘只转世界，手另起一份矩阵不受影响。顺序同 1.20.1：先平移，再 roll、pitch、yaw。
    @SubscribeEvent
    public static void tiltCamera(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getMinecraft();
        var player = mc.player;
        if (player == null || owner.get() != player || mc.getRenderViewEntity() != player
                || !firstPerson(mc) || !player.isEntityAlive() || MercyClient.isActive()) return;
        double now = player.ticksExisted + (double) mc.getRenderPartialTicks();
        float pitch = TRACK.cameraPitch(now), yaw = TRACK.cameraYaw(now);
        float roll = TRACK.cameraRoll(now), sink = TRACK.cameraSink(now);
        float surge = TRACK.cameraSurge(now);
        if (pitch == 0 && yaw == 0 && roll == 0 && sink == 0 && surge == 0) return;
        int sign = arm == EnumHandSide.LEFT ? -1 : 1;
        GlStateManager.translate(0, sink / 16, surge / 16);
        GlStateManager.rotate(sign * roll, 0, 0, 1);
        GlStateManager.rotate(pitch, 1, 0, 0);
        GlStateManager.rotate(sign * yaw, 0, 1, 0);
    }

    // 排在处决接管手的监听（order 1）之后。取消过的事件这里收不到，处决期间不画。
    @SubscribeEvent(order = 2)
    public static void onRenderHand(RenderHandEvent event) {
        if (render(event.getHand(), event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight())) {
            event.setCanceled(true);
        }
    }

    private static ItemStack shownMainHand(Minecraft mc) {
        ItemStack stack = Reflect.get(MAIN_STACK, mc.getItemRenderer());
        return stack == null ? ItemStack.EMPTY : stack;
    }

    private static boolean render(EnumHand hand, PoseStack poses, MultiBufferSource buffers, int light) {
        if (hand != EnumHand.MAIN_HAND) return bothHands;
        Minecraft mc = Minecraft.getMinecraft();
        AbstractClientPlayer player = mc.player;
        if (player == null) return false;
        ItemStack stack = shownMainHand(mc);
        float partialTick = mc.getRenderPartialTicks();
        WeaponTrait trait = WeaponTrait.of(stack.getItem());
        if (trait == null) shown = null;
        if (trait == null || mc.getRenderViewEntity() != player
                || !firstPerson(mc) || !player.isEntityAlive() || player.isSpectator()
                || player.getHeldItemMainhand().getItem() != stack.getItem() || MercyClient.isActive()
                || (mc.playerController != null && mc.playerController.getIsHittingBlock())) {
            TRACK.reset();
            return false;
        }
        MeleeMove move = moveOf(stack.getItem(), trait);
        boolean using = player.isHandActive();
        if (using && (!move.charges() || player.getActiveHand() != hand)) {
            TRACK.reset();
            return false;
        }

        double now = player.ticksExisted + (double) partialTick;
        if (select(player, stack.getItem())) TRACK.draw(move, now);
        int swing = player.isSwingInProgress && player.swingingHand == hand && attacking(player)
                ? player.swingProgressInt : -2;
        float charge = using ? player.getItemInUseMaxCount() + partialTick : -1;
        MeleeMove.Pose pose = TRACK.advance(move, now, swing, charge, player.getCooldownPeriod());
        if (TRACK.takeSwingSound()) {
            var voice = KuvaLichSounds.melee(trait, move == MeleeMove.KUVA_GHOULSAW);
            KuvaSoundPlayer.play(KuvaSoundPlayer.self(voice.swing().get(), SoundCategory.PLAYERS, .76F, 1)
                    .variant(TRACK.swingStage()));
        }

        float accent = Math.min(1, Math.abs(pose.x()) * .11F + Math.abs(pose.pitch()) * .018F);
        float speed = player.prevLimbSwingAmount + (player.limbSwingAmount - player.prevLimbSwingAmount) * partialTick;
        float walk = speed * (1 - .72F * accent);
        float step = (player.limbSwing - player.limbSwingAmount * (1 - partialTick)) * .67F;
        float sway = (float) Math.sin(step) * walk;
        float breath = (float) Math.sin(now * .101) * .065F;
        boolean left = player.getPrimaryHand() == EnumHandSide.LEFT;
        int sign = left ? -1 : 1;
        boolean free = player.getHeldItemOffhand().isEmpty();
        float grip = TRACK.grip(), off = TRACK.offGrip(free);
        pose = move.held(pose, free ? 1 : off);
        if (left) pose = pose.mirror();
        TransformType context = left ? TransformType.FIRST_PERSON_LEFT_HAND : TransformType.FIRST_PERSON_RIGHT_HAND;
        float x = sign*(.56F + .012F*sway) + pose.x()/16;
        float y = -.52F + (pose.y()+breath-.32F*walk)/16;
        float z = -.72F + pose.z()/16;
        Quaternionf turn = new Quaternionf().rotationZYX((pose.roll()+sign*sway*1.4F)*RAD,
                pose.yaw()*RAD, (pose.pitch()-walk*1.5F)*RAD).rotateY(pose.twist()*RAD);
        Render<AbstractClientPlayer> renderer = mc.getRenderManager().getEntityRenderObject(player);
        boolean arms = (grip > 0 || off > 0) && !player.isInvisible() && renderer instanceof RenderPlayer;
        boolean saw = move == MeleeMove.KUVA_GHOULSAW;
        itemFrame = null;
        if (arms || saw) {
            // 握点从实际物品变换取，换主手或改了物品缩放都沿柄移动。
            PoseStack handle = new PoseStack();
            handle.translate(x,y,z);
            handle.mulPose(turn);
            IBakedModel model = mc.getRenderItem().getItemModelWithOverrides(stack, player.world, player);
            Matrix4f display = MeleeModel.display(model, context, left);
            handle.mulPoseMatrix(display);
            Matrix4f grasp = handle.last().pose();
            if (saw) itemFrame = viewFrame(grasp);
            if (arms) {
                RenderPlayer skin = (RenderPlayer) renderer;
                Vector3f shaft = move.twoHanded() && move.lateral() == 0
                        ? new Vector3f(0, 1, 0).mulDirection(grasp).normalize() : null;
                float center = shaft != null && TRACK.swingStage() == 3
                        ? MeleeMove.ease((.64F - Math.abs(x)) / .38F) * MeleeMove.ease((.49F - Math.abs(shaft.x)) / .32F)
                        : 0;
                // 挥过头顶再砸下去时前臂跟着翻，low 是砸到底的程度。
                float low = MeleeMove.ease((-pose.pitch()-13)/78);
                float lean = Math.max(-50, Math.min(50, .5F*pose.roll()));
                float scale = Math.max(.1F, display.getScale(new Vector3f()).y);
                float offset = move.palmOffset(sign, shaft, x, z);
                if (off > 0) {
                    float reach = move.hold + (move.span + pose.slide()) / scale;
                    Vector3f front = new Vector3f(move.lateral()/16,(reach-8)/16,0).mulPosition(grasp);
                    front.x -= offset;
                    front.lerp(new Vector3f(-sign*.54F,-.98F,-.58F),1-off);
                    ParazonLayer.drawGrip(skin, player, poses, buffers, light, left, front,
                            sign * (13 - 24 * low) + .42F * lean, shaft != null, shaft, center,
                            move.forearm(false, sign, shaft, front));
                    bothHands = true;
                }
                if (grip > 0) {
                    float hold = move.rearGrip(off, scale);
                    Vector3f rear = new Vector3f(0, (hold - 8) / 16, 0).mulPosition(grasp);
                    rear.x += offset * off;
                    if (move == MeleeMove.KUVA_GHOULSAW) rear.z += 1.44F / 16;
                    rear.lerp(new Vector3f(sign*.61F,-.97F,-.5F),1-grip);
                    float roll = move.twoHanded() ? -sign * (11 + 14 * low) + .28F * lean
                            : -sign * 14 + pose.roll() * .23F + pose.twist() * .11F;
                    ParazonLayer.drawGrip(skin, player, poses, buffers, light, !left, rear, roll, true, shaft, center,
                            move.forearm(true, sign, shaft, rear));
                }
            }
        }
        poses.pushPose();
        try {
            poses.translate(x, y, z);
            poses.mulPose(turn);
            // 物品走原版的画法：姿态乘进 GL 再画，显示变换和分件由物品模型自己带
            PoseStack.glPush(poses.last().pose());
            try {
                mc.getItemRenderer().renderItemSide(player, stack, context, left);
            } finally {
                PoseStack.glPop();
            }
        } finally {
            poses.popPose();
            itemFrame = null;
        }
        return true;
    }

    // 手的原点在模型视图矩阵里已经带了受伤和走路晃动，要乘上才是视空间。-0.5 是原版画物品前把模型挪到中心。
    private static Matrix4f viewFrame(Matrix4f grasp) {
        VIEW.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, VIEW);
        VIEW.rewind();
        return new Matrix4f().set(VIEW).mul(grasp).translate(-.5F, -.5F, -.5F);
    }
}
