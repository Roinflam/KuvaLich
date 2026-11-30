package pers.roinflam.kuvalich.client.mercy;

import net.minecraft.client.model.ModelBiped;
import net.minecraft.entity.player.EntityPlayer;
import pers.roinflam.kuvalich.bus.WeakEventRef;
import pers.roinflam.kuvalich.client.mercy.hook.MercyHeldItemLayer;
import pers.roinflam.kuvalich.mc112.gui.PoseStack;
import pers.roinflam.kuvalich.mc112.math.Axis;
import pers.roinflam.kuvalich.mc112.math.Mth;
import pers.roinflam.kuvalich.mc112.util.Reflect;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.EventPriority;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderPlayerEvent;
import pers.roinflam.kuvalich.config.EffectsDisplayConfig;
import pers.roinflam.kuvalich.utils.LogUtil;

/**
 * 处决时把整个玩家模型挪到整身轨道算出来的位置（见 {@link MercyPose} 的说明）
 *
 * <p>在原版转身子之前往矩阵里插一段：先挪到轨道上的位置，转到轨道的朝向，绕腰翻转，再把原版接下来要转的身体朝向抵掉。
 * 这样护甲、手里的东西、皮肤外层都跟着走，刀口的特效和服务端都不用管模型在哪。</p>
 *
 * <p>这一段插在原版 {@code setupRotations} 前面，那里的坐标系 x 朝右、y 朝上、z 朝后，所以往前翻是绕 x 转负角。</p>
 *
 * <p>1.12.2：Pre 的时候 GL 还在镜头原点，原版随后才平移到玩家脚下。这一段前后用玩家的渲染位置夹住
 * （先挪过去、最后挪回来），乘进 GL，Post 里弹掉。</p>
 */
@EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
public final class MercyBodyRender {

    /** 翻转绕的点离脚底多高（格） */
    static final float PIVOT = 0.85F;

    private static final MercyPose.Body BODY = new MercyPose.Body();
    private static final PoseStack MATRIX = new PoseStack();
    private static boolean pushed;
    /** 这一次 Pre 是被 {@link #onRenderPreFirst} 先取消掉的 */
    @Nullable
    private static RenderPlayerEvent.Pre forced;
    private static boolean warned;
    private static boolean warnedPose;
    @Nullable
    private static Field eventField;

    private MercyBodyRender() {
    }

    /**
     * 处决期间换回原版模型：改玩家模型的模组（Yes Steve Model 这类）在默认优先级的 Pre 里取消事件、自己画。
     * 这里抢在前面取消，它那个不收已取消事件的监听就被跳过，到 {@link #onRenderPre} 再把取消撤掉，原版渲染器照常往下画。
     * 不能反过来在事件里自己调原版渲染器：那会再发一次 Pre，又被它接走
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST, order = 1)
    public static void onRenderPreFirst(RenderPlayerEvent.Pre event) {
        forced = null;
        MercyHeldItemLayer.wrap(event.getRenderer());
        if (!EffectsDisplayConfig.mercyVanillaModel()) {
            return;
        }
        MercyClient.Exec e = MercyClient.byExecutor(event.getEntity().getEntityId());
        // 到交还为止：判错时记录还要留几秒，那时人已经能走动了，得回到它自己的模型
        if (e == null || e.elapsed() >= e.handbackMs) {
            return;
        }
        event.setCanceled(true);
        forced = event;
    }

    /** 撤销和挪位放在同一个监听里，中间不留别人插手的空档 */
    @SubscribeEvent(priority = EventPriority.LOW, receiveCanceled = true, order = 1)
    public static void onRenderPre(RenderPlayerEvent.Pre event) {
        if (event == forced) {
            event.setCanceled(false);
        }
        if (event.isCanceled()) {
            return;
        }
        EntityPlayer player = event.getEntity();
        MercyClient.Exec e = MercyClient.byExecutor(player.getEntityId());
        if (e == null || !MercyPose.body(e, e.elapsed(), BODY)) {
            return;
        }
        // 化作红光闪过去的那一下：整个人连同手里的刀都不画（影子在站位上，本来就不跟着动）
        if (BODY.hidden) {
            event.setCanceled(true);
            forced = null;
            return;
        }
        float pt = event.getPartialTick();
        float k = BODY.blend;
        double[] o = renderPos(event, player, pt);
        PoseStack ps = MATRIX;
        ps.setIdentity();
        ps.translate(o[0], o[1], o[2]);
        ps.translate((BODY.x - Mth.lerp(pt, player.prevPosX, player.posX)) * k,
                (BODY.y - Mth.lerp(pt, player.prevPosY, player.posY)) * k,
                (BODY.z - Mth.lerp(pt, player.prevPosZ, player.posZ)) * k);
        float bodyYaw = Mth.rotLerp(pt, player.prevRenderYawOffset, player.renderYawOffset);
        ps.mulPose(Axis.YP.rotationDegrees(180.0F - (bodyYaw + Mth.wrapDegrees(BODY.yaw - bodyYaw) * k)));
        if (BODY.flip != 0.0F || BODY.roll != 0.0F) {
            ps.translate(0.0F, PIVOT, 0.0F);
            ps.mulPose(Axis.XP.rotationDegrees(-BODY.flip * k));
            ps.mulPose(Axis.ZP.rotationDegrees(-BODY.roll * k));
            ps.translate(0.0F, -PIVOT, 0.0F);
        }
        ps.mulPose(Axis.YP.rotationDegrees(bodyYaw - 180.0F));
        ps.translate(-o[0], -o[1], -o[2]);
        PoseStack.glPush(ps.last().pose());
        pushed = true;
    }

    /**
     * 挪位之后又有人取消了这次渲染：Post 不会来，这里把矩阵弹回去。
     * 放行过的又被取消，说明有别的东西换了接管方式，处决期间会是它的模型站着不动，提示一次
     */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true, order = 1)
    public static void onRenderPreLast(RenderPlayerEvent.Pre event) {
        RenderPlayerEvent.Pre mine = forced;
        forced = null;
        if (!event.isCanceled()) {
            MercyPose.posed = false;
            MercyPose.expect = event.getRenderer().getMainModel();
            return;
        }
        if (pushed) {
            pushed = false;
            PoseStack.glPop();
        }
        if (event == mine && !warned) {
            warned = true;
            LogUtil.warn("处决期间换回原版玩家模型没有生效：玩家 " + event.getEntity().getName()
                    + " 的渲染在放行后又被取消，可能是改玩家模型的模组换了接管方式");
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, order = 1)
    public static void onRenderPost(RenderPlayerEvent.Post event) {
        if (pushed) {
            pushed = false;
            PoseStack.glPop();
        }
        MercyPose.expect = null;
        if (!MercyPose.posed && !warnedPose) {
            checkPosed(event);
        }
    }

    /**
     * 1.12.2：姿态靠注入，这一遍该摆却没摆上就记一行。注入整个没挂上时加载阶段已经报过，先拿一个新模型试一下，
     * 通的才是这个玩家的模型被别的模组换掉了（没调到原版的 setRotationAngles）
     */
    private static void checkPosed(RenderPlayerEvent.Post event) {
        EntityPlayer player = event.getEntity();
        MercyClient.Exec e = MercyClient.byExecutor(player.getEntityId());
        if (e == null || !MercyPose.posing(e) || MercyPose.firstPersonPass
                || player.isUser() && event.getRenderer().getRenderManager().renderViewEntity != player) {
            return;
        }
        warnedPose = true;
        MercyPose.probing = true;
        MercyPose.probeHit = false;
        try {
            new ModelBiped().setRotationAngles(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0625F, player);
        } finally {
            MercyPose.probing = false;
        }
        if (MercyPose.probeHit) {
            LogUtil.warn("处决姿态没有套到玩家 " + player.getName() + " 的模型上，可能是别的模组换了玩家模型："
                    + "处决期间这名玩家不摆处决姿势");
        }
    }

    // 1.12.2：事件包装没给渲染位置，从里面的 Forge 事件读；读不到按世界里的插值位置减镜头位置算
    private static double[] renderPos(RenderPlayerEvent event, EntityPlayer player, float pt) {
        double sneak = player.isSneaking() ? 0.125D : 0.0D;
        if (eventField == null) {
            eventField = Reflect.fieldOrNull(event.getClass(), "e", "e");
        }
        if (eventField != null && eventField.getDeclaringClass() == event.getClass()
                && Reflect.<WeakEventRef<?>>get(eventField, event).get()
                instanceof net.minecraftforge.client.event.RenderPlayerEvent forge) {
            return new double[]{forge.getX(), forge.getY() - sneak, forge.getZ()};
        }
        net.minecraft.client.renderer.entity.RenderManager rm = event.getRenderer().getRenderManager();
        return new double[]{Mth.lerp(pt, player.lastTickPosX, player.posX) - rm.viewerPosX,
                Mth.lerp(pt, player.lastTickPosY, player.posY) - rm.viewerPosY - sneak,
                Mth.lerp(pt, player.lastTickPosZ, player.posZ) - rm.viewerPosZ};
    }
}
