package pers.roinflam.kuvalich.client.motion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import pers.roinflam.kuvalich.client.mercy.MercyClient;
import pers.roinflam.kuvalich.client.mercy.ParazonLayer;
import pers.roinflam.kuvalich.client.sound.KuvaSoundPlayer;
import pers.roinflam.kuvalich.init.KuvaLichSounds;
import pers.roinflam.kuvalich.item.weapon.KuvaGhoulsaw;
import pers.roinflam.kuvalich.item.weapon.WeaponTrait;

import java.lang.ref.WeakReference;

public final class FirstPersonMelee {
    private static final float RAD = (float) (Math.PI / 180);
    private static final MeleeTrack TRACK = new MeleeTrack();

    private static WeakReference<AbstractClientPlayer> owner = new WeakReference<>(null);
    private static int slot = -1;
    private static HumanoidArm arm;
    private static Item shown;
    private static boolean bothHands;
    private static int attackTick = Integer.MIN_VALUE;
    private static int contactTick, lastStage;
    private static WeakReference<LivingEntity> bitten = new WeakReference<>(null);

    public static void beginFrame() {
        bothHands = false;
    }

    private FirstPersonMelee() {}

    private static MeleeMove moveOf(Item item, WeaponTrait trait) {
        return item instanceof KuvaGhoulsaw ? MeleeMove.KUVA_GHOULSAW : MeleeMove.valueOf(trait.name());
    }

    private static boolean select(AbstractClientPlayer player, Item item) {
        int selected = player.getInventory().selected;
        HumanoidArm side = player.getMainArm();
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
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.getCameraEntity() == mc.player && mc.options.getCameraType().isFirstPerson()) {
            Item item = mc.player.getMainHandItem().getItem();
            select(mc.player, item);
            TRACK.onSlam(moveOf(item, weapon), mc.player.tickCount + (double) mc.getTimer().getGameTimeDeltaPartialTick(false), stage);
        }
    }

    /** 放手动作跟随服务端已经确认的重击。蓄力不足或被打断只放下武器。 */
    public static void onHeavy(int entityId, int variant) {
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || player.getId() != entityId || mc.getCameraEntity() != player
                || !mc.options.getCameraType().isFirstPerson()) return;
        WeaponTrait trait = WeaponTrait.byId(variant - WeaponTrait.HEAVY);
        Item item = player.getMainHandItem().getItem();
        if (trait != null && WeaponTrait.of(item) == trait) {
            MeleeMove move = moveOf(item, trait);
            select(player, item);
            TRACK.release(move, player.tickCount + (double) mc.getTimer().getGameTimeDeltaPartialTick(false));
        }
    }

    /** 点在实体上的那一下交给动作去演。返回编号，0 表示眼下没有在演这件武器。 */
    static int press(LocalPlayer player, LivingEntity target, LivingEntity pending) {
        Minecraft mc = Minecraft.getInstance();
        Item item = player.getMainHandItem().getItem();
        WeaponTrait trait = WeaponTrait.of(item);
        if (trait == null || owner.get() != player || shown != item || slot != player.getInventory().selected
                || mc.getCameraEntity() != player || !mc.options.getCameraType().isFirstPerson()
                || player.isUsingItem()) return 0;
        // 点击发生在这一 tick 的输入阶段，之后画出来的帧从下一个 tickCount 算起。
        boolean repeat = target == (pending == null ? bitten.get() : pending);
        return TRACK.press(moveOf(item, trait), player.tickCount + 1D, player.getCurrentItemAttackStrengthDelay(), repeat);
    }

    /** 按下攻击键的那一 tick。开门、按按钮、用方块也会让手挥一下，那些不算出手。 */
    public static void onAttackKey(LocalPlayer player) {
        if (player != null) attackTick = player.tickCount;
    }

    private static boolean attacking(AbstractClientPlayer player) {
        // 挥手从 -1 起每 tick 加一，倒推回去就是它开始的那一 tick。
        return Math.abs(player.tickCount - player.swingTime - 1 - attackTick) <= 1;
    }

    // 只在第一人称时有效：切到第三人称后不再推进动作，留下的状态是旧的。
    public static boolean striking(LivingEntity entity) {
        Minecraft mc = Minecraft.getInstance();
        return entity != null && entity == owner.get() && mc.getCameraEntity() == entity
                && mc.options.getCameraType().isFirstPerson() && TRACK.striking();
    }

    static double strikeTime(int id) {
        return TRACK.strikeTime(id);
    }

    static void connect(int id, LivingEntity target) {
        if (!TRACK.connect(id)) return;
        bitten = new WeakReference<>(target);
        lastStage = TRACK.contactStage();
        contactTick = target.tickCount;
    }

    // 命中回包晚于下一次起手时，仍按刚才落在该目标上的段数取声。
    public static int soundStage(LivingEntity player, int targetId) {
        LivingEntity target = bitten.get();
        if (player != owner.get() || shown != player.getMainHandItem().getItem()
                || target == null || target.getId() != targetId || player.level() != target.level()) return 0;
        int age = target.tickCount - contactTick;
        return age >= 0 && age <= 10 ? lastStage : 0;
    }

    /** 锯盘咬在目标上的力度，0 到 1。和 striking 一样只在第一人称时有效。 */
    public static float biting(LivingEntity entity) {
        Minecraft mc = Minecraft.getInstance();
        if (entity == null || entity != owner.get() || mc.getCameraEntity() != entity
                || !mc.options.getCameraType().isFirstPerson()) return 0;
        return TRACK.bite(entity.tickCount + (double) mc.getTimer().getGameTimeDeltaPartialTick(false));
    }

    public static boolean sawDownstroke() {
        return TRACK.sawDownstroke();
    }

    public static boolean sawTarget(int entityId) {
        if (!(shown instanceof KuvaGhoulsaw)) return false;
        LivingEntity target = bitten.get();
        return target != null && target.getId() == entityId && contactStage(Minecraft.getInstance().player) > 0;
    }

    public static float opening(LivingEntity entity) {
        return entity != null && entity == owner.get() && shown == entity.getMainHandItem().getItem()
                ? TRACK.opening() : 0;
    }

    public static int contactStage(LivingEntity entity) {
        return striking(entity) && shown == entity.getMainHandItem().getItem() ? TRACK.contactStage() : 0;
    }

    static LivingEntity bitten() {
        return bitten.get();
    }

    public static boolean tiltCamera(PoseStack poses, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || owner.get() != player || mc.getCameraEntity() != player
                || !mc.options.getCameraType().isFirstPerson() || !player.isAlive()) return false;
        double now = player.tickCount + (double) partialTick;
        // 跟着「画面扭曲效果」这个辅助功能滑块走，调低的人少晃。
        float scale = mc.options.screenEffectScale().get().floatValue();
        float pitch = TRACK.cameraPitch(now) * scale, yaw = TRACK.cameraYaw(now) * scale;
        float roll = TRACK.cameraRoll(now) * scale, sink = TRACK.cameraSink(now) * scale;
        float surge = TRACK.cameraSurge(now) * scale;
        if (pitch == 0 && yaw == 0 && roll == 0 && sink == 0 && surge == 0) return false;
        int sign = arm == HumanoidArm.LEFT ? -1 : 1;
        poses.translate(0, sink / 16, surge / 16);
        poses.mulPose(Axis.ZP.rotationDegrees(sign * roll));
        poses.mulPose(Axis.XP.rotationDegrees(pitch));
        poses.mulPose(Axis.YP.rotationDegrees(sign * yaw));
        return true;
    }

    public static boolean render(ItemInHandRenderer renderer, AbstractClientPlayer player, float partialTick,
                                 InteractionHand hand, ItemStack stack, PoseStack poses,
                                 MultiBufferSource buffers, int light) {
        if (hand != InteractionHand.MAIN_HAND) return bothHands;
        Minecraft mc = Minecraft.getInstance();
        WeaponTrait trait = WeaponTrait.of(stack.getItem());
        if (trait == null) shown = null;
        if (trait == null || mc.player != player || mc.getCameraEntity() != player
                || !mc.options.getCameraType().isFirstPerson() || !player.isAlive() || player.isSpectator()
                || player.getMainHandItem().getItem() != stack.getItem() || MercyClient.isActive()
                || (mc.gameMode != null && mc.gameMode.isDestroying())) {
            TRACK.reset();
            return false;
        }
        MeleeMove move = moveOf(stack.getItem(), trait);
        boolean using = player.isUsingItem();
        if (using && (!move.charges() || player.getUsedItemHand() != hand)) {
            TRACK.reset();
            return false;
        }

        double now = player.tickCount + (double) partialTick;
        if (select(player, stack.getItem())) TRACK.draw(move, now);
        int swing = player.swinging && player.swingingArm == hand && attacking(player) ? player.swingTime : -2;
        float charge = using ? player.getTicksUsingItem() + partialTick : -1;
        MeleeMove.Pose pose = TRACK.advance(move, now, swing, charge, player.getCurrentItemAttackStrengthDelay());
        if (TRACK.takeSwingSound()) {
            var voice = KuvaLichSounds.melee(trait, move == MeleeMove.KUVA_GHOULSAW);
            KuvaSoundPlayer.play(KuvaSoundPlayer.self(voice.swing().get(), SoundSource.PLAYERS, .76F, 1)
                    .variant(TRACK.swingStage()));
        }

        float accent = Math.min(1, Math.abs(pose.x()) * .11F + Math.abs(pose.pitch()) * .018F);
        float walk = player.walkAnimation.speed(partialTick) * (1 - .72F * accent);
        float step = player.walkAnimation.position(partialTick) * .67F;
        float sway = (float) Math.sin(step) * walk;
        float breath = (float) Math.sin(now * .101) * .065F;
        boolean left = player.getMainArm() == HumanoidArm.LEFT;
        int sign = left ? -1 : 1;
        boolean free = player.getOffhandItem().isEmpty();
        float grip = TRACK.grip(), off = TRACK.offGrip(free);
        pose = move.held(pose, free ? 1 : off);
        if (left) pose = pose.mirror();
        ItemDisplayContext context = left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        float x = sign*(.56F + .012F*sway) + pose.x()/16;
        float y = -.52F + (pose.y()+breath-.32F*walk)/16;
        float z = -.72F + pose.z()/16;
        Quaternionf turn = new Quaternionf().rotationZYX((pose.roll()+sign*sway*1.4F)*RAD,
                pose.yaw()*RAD, (pose.pitch()-walk*1.5F)*RAD).rotateY(pose.twist()*RAD);
        if ((grip > 0 || off > 0) && !player.isInvisible()
                && mc.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer skin) {
            // 握点从实际物品变换取，换主手或改了物品缩放都沿柄移动。
            PoseStack handle = new PoseStack();
            handle.translate(x,y,z);
            handle.mulPose(turn);
            ItemTransform display = mc.getItemRenderer().getModel(stack,player.level(),player,0)
                    .getTransforms().getTransform(context);
            display.apply(left,handle);
            Matrix4f grasp = handle.last().pose();
            Vector3f shaft = move.twoHanded() && move.lateral() == 0
                    ? grasp.transformDirection(0, 1, 0, new Vector3f()).normalize() : null;
            float center = shaft != null && TRACK.swingStage() == 3
                    ? MeleeMove.ease((.64F - Math.abs(x)) / .38F) * MeleeMove.ease((.49F - Math.abs(shaft.x)) / .32F)
                    : 0;
            // 挥过头顶再砸下去时前臂跟着翻，low 是砸到底的程度。
            float low = MeleeMove.ease((-pose.pitch()-13)/78);
            float lean = Math.max(-50, Math.min(50, .5F*pose.roll()));
            float scale = Math.max(.1F, display.scale.y());
            float offset = move.palmOffset(sign, shaft, x, z);
            if (off > 0) {
                float reach = move.hold + (move.span + pose.slide()) / scale;
                Vector3f front = grasp.transformPosition(move.lateral()/16,(reach-8)/16,0,new Vector3f());
                front.x -= offset;
                front.lerp(new Vector3f(-sign*.54F,-.98F,-.58F),1-off);
                ParazonLayer.drawGrip(skin, player, poses, buffers, light, left, front,
                        sign * (13 - 24 * low) + .42F * lean, shaft != null, shaft, center,
                        move.forearm(false, sign, shaft, front));
                bothHands = true;
            }
            if (grip > 0) {
                float hold = move.rearGrip(off, scale);
                Vector3f rear = grasp.transformPosition(0, (hold - 8) / 16, 0, new Vector3f());
                rear.x += offset * off;
                if (move == MeleeMove.KUVA_GHOULSAW) rear.z += 1.44F / 16;
                rear.lerp(new Vector3f(sign*.61F,-.97F,-.5F),1-grip);
                float roll = move.twoHanded() ? -sign * (11 + 14 * low) + .28F * lean
                        : -sign * 14 + pose.roll() * .23F + pose.twist() * .11F;
                ParazonLayer.drawGrip(skin, player, poses, buffers, light, !left, rear, roll, true, shaft, center,
                        move.forearm(true, sign, shaft, rear));
            }
        }
        poses.pushPose();
        try {
            poses.translate(x, y, z);
            poses.mulPose(turn);
            renderer.renderItem(player, stack, context, left, poses, buffers, light);
        } finally {
            poses.popPose();
        }
        return true;
    }
}
