package pers.roinflam.kuvalich.client.fx;

import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.particle.IParticleFactory;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import pers.roinflam.kuvalich.config.EffectsDisplayConfig;
import pers.roinflam.kuvalich.mc112.math.Mth;
import pers.roinflam.kuvalich.mc112.math.Vector3f;
import pers.roinflam.kuvalich.mc112.render.Camera;
import pers.roinflam.kuvalich.mc112.render.RenderType;
import pers.roinflam.kuvalich.mc112.render.VertexConsumer;

/**
 * 本模组所有自制粒子的统一实现，参数全由 {@link KuvaParticles.Builder} 给
 *
 * <ul>
 *   <li>颜色寿命内从 color 插到 color2；尺寸按曲线从 s0 走到 s1（尺寸是整张贴图的边长，单位格）；
 *       透明度 = alpha × 透明度曲线。曲线按毫秒取，弹出、闪烁这类按绝对时间走的不会被寿命拉慢。</li>
 *   <li>重力、阻力直接是每 tick 的量（速度单位格/tick），不经过原版的 0.04 系数。</li>
 *   <li>光效（光点、火花、光环、印记、数据光点）走加法混合 + 全亮；雾走柔和透明混合、亮度不低于 8；
 *       碎晶等「发光的物质」走原版透明混合 + 全亮。关掉加法发光、或自制着色器没建成时一律退回原版透明混合，透明度 ×1.3。</li>
 *   <li>不做方块碰撞（液滴除外：落地时在原地留一个同色的溅痕再消失）；包围盒每 tick 按当前尺寸设，粒子引擎拿它做视锥剔除。
 *       拉长的火花中心出屏也不整条消失。</li>
 *   <li>溅痕寿命内顺播四帧、最后 10 tick 淡出；泡泡存活期两帧交替、最后 3 tick 换成破开的两帧，边上浮边左右摆。</li>
 *   <li>加法混合的粒子透明度再乘白天补偿（{@link KuvaFxDirector#additiveScale}），生成时按位置算一次。</li>
 * </ul>
 *
 * <p>1.12.2：放在原版粒子引擎的第 3 层只为让它 tick、满了挤掉、换世界清表，引擎那边不画；
 * 画由 {@link KuvaParticleRenderTypes} 在世界阶段里统一做。</p>
 */
public class KuvaParticle extends Particle {

    private static final int FULL_BRIGHT = 0xF000F0;
    private static final float MS_PER_TICK = 50.0F;
    /** 数据光点的横向摆动：0.6 Hz、0.05 格 */
    private static final float SWAY_OMEGA = (float) (Math.PI * 2.0D * 0.6D / 20.0D);
    private static final float SWAY_AMP = 0.05F;

    /** 拉长朝向画四个顶点用的临时量（只在渲染线程用，不在每帧分配） */
    private static final Vector3f TMP_D = new Vector3f();
    private static final Vector3f TMP_VIEW = new Vector3f();
    private static final Vector3f TMP_SIDE = new Vector3f();
    private static final Vector3f TMP_E1 = new Vector3f();
    private static final Vector3f TMP_E2 = new Vector3f();
    private static final float[][] TMP_QUAD = new float[4][5];
    /** 朝相机的四个角，先后同 1.20.1 的 SingleQuadParticle */
    private static final float[][] CORNERS = {{-1.0F, -1.0F}, {-1.0F, 1.0F}, {1.0F, 1.0F}, {1.0F, -1.0F}};

    /** 液滴落地留下的溅痕比液滴大多少 */
    private static final float SPLAT_FROM_DROP = 3.0F;

    final KuvaParticles.Kind kind;
    private final KuvaParticles.Orient orient;
    private final KuvaSprites.SpriteSet sprites;
    private final int color;
    private final int color2;
    private final float alpha0;
    private final float s0;
    private final float s1;
    private final FxCurve sizeCurve;
    private final FxCurve alphaCurve;
    private final float drag;
    private final float spin;
    private final Entity home;
    private final float homeStrength;
    private final RenderType renderType;
    private final float alphaMul;
    private final float swayPhase;
    private KuvaSprites.Sprite sprite;

    /** 拉长朝向用的方向（速度接近 0 时沿用上一次的方向） */
    private float dirX, dirY, dirZ;
    /** 最近一次被粒子引擎 tick 时的预算计数，用来判断是不是已经被挤掉了 */
    int lastTicked;

    KuvaParticle(WorldClient level, KuvaParticles.Builder b, KuvaSprites.SpriteSet sprites) {
        super(level, b.x, b.y, b.z);
        this.kind = b.kind;
        this.orient = b.orient;
        this.sprites = sprites;
        this.color = b.color;
        this.color2 = b.color2 < 0 ? b.color : b.color2;
        this.s0 = b.size0;
        this.s1 = b.size1;
        this.sizeCurve = b.sizeCurve;
        this.alphaCurve = b.alphaCurve;
        this.drag = b.drag;
        this.spin = b.spin;
        this.home = b.homeTarget;
        this.homeStrength = b.homeStrength;
        this.particleGravity = b.gravity;
        this.particleMaxAge = Math.max(1, b.life);
        this.motionX = b.vx;
        this.motionY = b.vy;
        this.motionZ = b.vz;
        this.canCollide = b.kind == KuvaParticles.Kind.DROP;
        this.particleAngle = b.spin != 0.0F || b.kind == KuvaParticles.Kind.SPLAT ? rand.nextFloat() * Mth.TWO_PI : 0.0F;
        this.prevParticleAngle = this.particleAngle;
        this.swayPhase = rand.nextFloat() * Mth.TWO_PI;
        this.lastTicked = FxBudget.tickCounter();

        float len = Mth.sqrt((float) (b.vx * b.vx + b.vy * b.vy + b.vz * b.vz));
        if (len > 1.0E-5F) {
            dirX = (float) b.vx / len;
            dirY = (float) b.vy / len;
            dirZ = (float) b.vz / len;
        } else {
            dirX = 1.0F;
        }

        switch (b.kind) {
            case GLYPH -> setSprite(sprites.get(KuvaParticles.glyphSprite(b.glyphKind, b.glyphCard),
                    KuvaParticles.GLYPH_SPRITES - 1));
            case SHARD, MIST -> pickVariant(sprites, b.variant, 4);
            case HEX -> pickVariant(sprites, b.variant, 2);
            case SPLAT, BUBBLE -> setSprite(sprites.get(0, 3));
            default -> setSprite(sprites.get(0, 1));
        }

        // 1.12.2 没有自制着色器，固定管线总能画：只看「加法发光」开关
        boolean glow = EffectsDisplayConfig.additiveGlow();
        RenderType type;
        switch (b.kind) {
            case MIST -> type = glow ? KuvaParticleRenderTypes.SOFT : null;
            case SHARD, DROP, SPLAT, BUBBLE -> type = KuvaParticleRenderTypes.SHEET_TRANSLUCENT;
            default -> type = glow ? KuvaParticleRenderTypes.ADDITIVE : null;
        }
        if (type == null) {
            this.renderType = KuvaParticleRenderTypes.SHEET_TRANSLUCENT;
            this.alphaMul = 1.3F;
        } else {
            this.renderType = type;
            // 加法层在白天露天的地方压暗一些（透明混合的雾不乘）；按生成时的位置算一次，粒子活不了几秒
            this.alphaMul = type == KuvaParticleRenderTypes.ADDITIVE && !b.rawAdditive
                    ? KuvaFxDirector.additiveScale(b.x, b.y, b.z) : 1.0F;
        }
        this.alpha0 = b.alpha;
        setColorAt(0.0F);
        updateBox(sizeAt(0.0F));
    }

    /** 指定了变体就取那一张，没指定就随机 */
    private void pickVariant(KuvaSprites.SpriteSet set, int variant, int count) {
        if (variant < 0) {
            pickSprite(set);
        } else {
            setSprite(set.get(Mth.clamp(variant, 0, count - 1), count - 1));
        }
    }

    private void setSprite(KuvaSprites.Sprite sprite) {
        this.sprite = sprite;
    }

    private void pickSprite(KuvaSprites.SpriteSet set) {
        setSprite(set.get(rand));
    }

    World level() {
        return world;
    }

    // ==================== 每 tick ====================

    @Override
    public void onUpdate() {
        lastTicked = FxBudget.tickCounter();
        KuvaParticleRenderTypes.ticked(lastTicked);
        prevPosX = posX;
        prevPosY = posY;
        prevPosZ = posZ;
        prevParticleAngle = particleAngle;
        if (particleAge++ >= particleMaxAge) {
            setExpired();
            return;
        }
        if (home != null && home.isEntityAlive() && homeStrength > 0.0F) {
            double tx = home.posX - posX;
            double ty = home.posY + home.height * 0.62D - posY;
            double tz = home.posZ - posZ;
            // 期望速度：剩下的距离的四分之一，按强度往那边拐
            motionX += (tx * 0.25D - motionX) * homeStrength;
            motionY += (ty * 0.25D - motionY) * homeStrength;
            motionZ += (tz * 0.25D - motionZ) * homeStrength;
        } else {
            motionY -= particleGravity;
        }
        if (kind == KuvaParticles.Kind.DROP) {
            if (tickDrop()) {
                return;
            }
        } else {
            double nx = posX + motionX;
            double ny = posY + motionY;
            double nz = posZ + motionZ;
            if ((kind == KuvaParticles.Kind.MOTE || kind == KuvaParticles.Kind.BUBBLE) && home == null) {
                float a = SWAY_AMP * (Mth.sin(SWAY_OMEGA * particleAge + swayPhase)
                        - Mth.sin(SWAY_OMEGA * (particleAge - 1) + swayPhase));
                nx += a;
                nz += a * 0.6F;
            }
            posX = nx;
            posY = ny;
            posZ = nz;
        }
        if (kind == KuvaParticles.Kind.SPLAT) {
            // 寿命内顺播四帧
            setSprite(sprites.get(Math.min(3, particleAge * 4 / Math.max(1, particleMaxAge)), 3));
        } else if (kind == KuvaParticles.Kind.BUBBLE) {
            // 存活期 0 / 1 两帧每 2 tick 交替，最后 3 tick 换成破开的 2、3 帧
            int left = particleMaxAge - particleAge;
            int frame = left > 3 ? (particleAge >> 1) & 1 : (left > 1 ? 2 : 3);
            setSprite(sprites.get(frame, 3));
        }
        motionX *= drag;
        motionY *= drag;
        motionZ *= drag;
        particleAngle += spin;

        float len = Mth.sqrt((float) (motionX * motionX + motionY * motionY + motionZ * motionZ));
        if (len > 1.0E-4F) {
            dirX = (float) motionX / len;
            dirY = (float) motionY / len;
            dirZ = (float) motionZ / len;
        }
        updateBox(sizeAt(particleAge * MS_PER_TICK));
    }

    /**
     * 液滴：按方块碰撞移动，落地就在原地留一个同色溅痕、自己消失。返回 true 表示已经移除
     */
    private boolean tickDrop() {
        setBoundingBox(new AxisAlignedBB(posX - 0.04D, posY, posZ - 0.04D, posX + 0.04D, posY + 0.08D, posZ + 0.04D));
        move(motionX, motionY, motionZ);
        if (!onGround) {
            return false;
        }
        float t = FxCurve.clamp01(particleAge * MS_PER_TICK / lifeMs());
        int c = color == color2 ? color : FxCurve.lerpColor(color, color2, t);
        float s = sizeAt(particleAge * MS_PER_TICK) * SPLAT_FROM_DROP;
        KuvaParticles.splat(posX, posY, posZ).color(c).alpha(Math.min(1.0F, alpha0 * 0.95F)).size(s, s * 1.15F).life(30)
                .orient(KuvaParticles.Orient.GROUND).spawn();
        setExpired();
        return true;
    }

    private void updateBox(float size) {
        float h = Math.max(0.1F, orient == KuvaParticles.Orient.VELOCITY ? size : size * 0.5F);
        setBoundingBox(new AxisAlignedBB(posX - h, posY - h, posZ - h, posX + h, posY + h, posZ + h));
    }

    // Forge 给 Particle 加的方法，故意不写 @Override：Forge 上照常覆写，原版没有粒子剔除，别的平台上没人调也无妨
    // 1.12.2：引擎不剔除，KuvaParticleRenderTypes 画的时候照这个判
    public boolean shouldCull() {
        // 拉长的火花：中心出屏时整条还该看得见，干脆不剔除（数量本来就少）
        return orient != KuvaParticles.Orient.VELOCITY;
    }

    // ==================== 外观 ====================

    private float lifeMs() {
        return particleMaxAge * MS_PER_TICK;
    }

    private float sizeAt(float ageMs) {
        return s0 + (s1 - s0) * sizeCurve.eval(ageMs, lifeMs());
    }

    private void setColorAt(float ageMs) {
        float t = FxCurve.clamp01(ageMs / lifeMs());
        int c = color == color2 ? color : FxCurve.lerpColor(color, color2, t);
        particleRed = ((c >> 16) & 0xFF) / 255.0F;
        particleGreen = ((c >> 8) & 0xFF) / 255.0F;
        particleBlue = (c & 0xFF) / 255.0F;
        float curve = kind == KuvaParticles.Kind.SPLAT
                // 溅痕：一直实着，最后 10 tick 线性淡掉
                ? FxCurve.clamp01((lifeMs() - ageMs) / (10.0F * MS_PER_TICK))
                : alphaCurve.eval(ageMs, lifeMs());
        particleAlpha = Mth.clamp(alpha0 * curve * alphaMul, 0.0F, 1.0F);
    }

    public float getQuadSize(float partialTick) {
        return sizeAt((particleAge + partialTick) * MS_PER_TICK) * 0.5F;
    }

    private float getU0() {
        return sprite.getU0();
    }

    private float getU1() {
        return sprite.getU1();
    }

    private float getV0() {
        return sprite.getV0();
    }

    private float getV1() {
        return sprite.getV1();
    }

    /** 第 3 层原版引擎只调这里、不开批，画在 {@link #render} */
    @Override
    public void renderParticle(BufferBuilder buffer, Entity entity, float partialTicks, float rotX, float rotZ,
                               float rotYZ, float rotXY, float rotXZ) {
    }

    @Override
    public int getFXLayer() {
        return 3;
    }

    /** 顶点给「世界坐标 − 镜头位置」，调用方负责乘镜头的旋转 */
    public void render(VertexConsumer vc, Camera camera, float partialTick) {
        float ageMs = (particleAge + partialTick) * MS_PER_TICK;
        setColorAt(ageMs);
        if (particleAlpha <= 0.002F) {
            return;
        }
        switch (orient) {
            case VELOCITY -> renderStretched(vc, camera, partialTick, ageMs);
            case GROUND -> renderGround(vc, camera, partialTick, ageMs);
            default -> renderBillboard(vc, camera, partialTick);
        }
    }

    /** 1.20.1 SingleQuadParticle.render 的同一套：四角先绕视线转 roll，再铺到镜头的左、上两轴 */
    private void renderBillboard(VertexConsumer vc, Camera camera, float pt) {
        Vec3d cam = camera.getPosition();
        float px = (float) (Mth.lerp(pt, prevPosX, posX) - cam.x);
        float py = (float) (Mth.lerp(pt, prevPosY, posY) - cam.y);
        float pz = (float) (Mth.lerp(pt, prevPosZ, posZ) - cam.z);
        float cos = 1.0F;
        float sin = 0.0F;
        if (particleAngle != 0.0F) {
            float r = Mth.lerp(pt, prevParticleAngle, particleAngle);
            cos = Mth.cos(r);
            sin = Mth.sin(r);
        }
        Vector3f left = camera.getLeftVector();
        Vector3f up = camera.getUpVector();
        float size = getQuadSize(pt);
        float u0 = getU0(), u1 = getU1(), v0 = getV0(), v1 = getV1();
        int light = getBrightnessForRender(pt);
        for (int i = 0; i < 4; i++) {
            float cx = CORNERS[i][0];
            float cy = CORNERS[i][1];
            float rx = (cx * cos - cy * sin) * size;
            float ry = (cx * sin + cy * cos) * size;
            float u = i < 2 ? u1 : u0;
            float v = i == 0 || i == 3 ? v1 : v0;
            vc.vertex(px + left.x() * rx + up.x() * ry, py + left.y() * rx + up.y() * ry, pz + left.z() * rx + up.z() * ry)
                    .uv(u, v).color(particleRed, particleGreen, particleBlue, particleAlpha).uv2(light).endVertex();
        }
    }

    /** 沿速度方向在屏幕上拉长：长 = 当前尺寸，宽按长度取 0.03~0.08 格 */
    private void renderStretched(VertexConsumer vc, Camera camera, float pt, float ageMs) {
        Vec3d cam = camera.getPosition();
        float px = (float) (Mth.lerp(pt, prevPosX, posX) - cam.x);
        float py = (float) (Mth.lerp(pt, prevPosY, posY) - cam.y);
        float pz = (float) (Mth.lerp(pt, prevPosZ, posZ) - cam.z);
        float len = sizeAt(ageMs);
        if (kind == KuvaParticles.Kind.DROP) {
            len *= 1.5F;
        }
        float half = len * 0.5F;
        // 贴图里的亮线只占条带高度的三成左右，条带本身得宽一些：太窄时最近邻采样会跳过亮线，星芒看着像虚线
        float w = Mth.clamp(len * 0.3F, 0.08F, 0.16F) * 0.5F;
        if (kind == KuvaParticles.Kind.DROP) {
            w = sizeAt(ageMs) * 0.35F;
        }

        Vector3f d = TMP_D.set(dirX, dirY, dirZ);
        Vector3f view = TMP_VIEW.set(px, py, pz);
        if (view.lengthSquared() < 1.0E-6F) {
            view.set(camera.getLookVector());
        }
        view.normalize();
        Vector3f side = TMP_SIDE.set(d).cross(view);
        if (side.lengthSquared() < 1.0E-6F) {
            side.set(camera.getUpVector());
        }
        side.normalize().mul(w);
        d.mul(half);

        float u0 = getU0(), u1 = getU1(), v0 = getV0(), v1 = getV1();
        int light = getBrightnessForRender(pt);
        // p0 = -d -s, p1 = -d +s, p2 = +d +s, p3 = +d -s；法线朝相机才是正面（逆时针）
        Vector3f e1 = TMP_E1.set(side).mul(2.0F);
        Vector3f e2 = TMP_E2.set(d).mul(2.0F).add(side.x() * 2.0F, side.y() * 2.0F, side.z() * 2.0F);
        boolean flip = e1.cross(e2).dot(view) > 0.0F;
        float[][] p = TMP_QUAD;
        setQ(p[0], px - d.x() - side.x(), py - d.y() - side.y(), pz - d.z() - side.z(), u0, v1);
        setQ(p[1], px - d.x() + side.x(), py - d.y() + side.y(), pz - d.z() + side.z(), u0, v0);
        setQ(p[2], px + d.x() + side.x(), py + d.y() + side.y(), pz + d.z() + side.z(), u1, v0);
        setQ(p[3], px + d.x() - side.x(), py + d.y() - side.y(), pz + d.z() - side.z(), u1, v1);
        for (int i = 0; i < 4; i++) {
            float[] q = p[flip ? 3 - i : i];
            vc.vertex(q[0], q[1], q[2]).uv(q[3], q[4]).color(particleRed, particleGreen, particleBlue, particleAlpha)
                    .uv2(light).endVertex();
        }
    }

    private static void setQ(float[] q, float x, float y, float z, float u, float v) {
        q[0] = x;
        q[1] = y;
        q[2] = z;
        q[3] = u;
        q[4] = v;
    }

    /** 水平贴地（离地 0.01 格），朝上为正面 */
    private void renderGround(VertexConsumer vc, Camera camera, float pt, float ageMs) {
        Vec3d cam = camera.getPosition();
        float px = (float) (Mth.lerp(pt, prevPosX, posX) - cam.x);
        float py = (float) (Mth.lerp(pt, prevPosY, posY) - cam.y) + 0.01F;
        float pz = (float) (Mth.lerp(pt, prevPosZ, posZ) - cam.z);
        float h = sizeAt(ageMs) * 0.5F;
        float r = Mth.lerp(pt, prevParticleAngle, particleAngle);
        float c = Mth.cos(r) * h, s = Mth.sin(r) * h;
        float u0 = getU0(), u1 = getU1(), v0 = getV0(), v1 = getV1();
        int light = getBrightnessForRender(pt);
        vc.vertex(px - c - s, py, pz - s + c).uv(u0, v1).color(particleRed, particleGreen, particleBlue, particleAlpha).uv2(light).endVertex();
        vc.vertex(px + c - s, py, pz + s + c).uv(u1, v1).color(particleRed, particleGreen, particleBlue, particleAlpha).uv2(light).endVertex();
        vc.vertex(px + c + s, py, pz + s - c).uv(u1, v0).color(particleRed, particleGreen, particleBlue, particleAlpha).uv2(light).endVertex();
        vc.vertex(px - c + s, py, pz - s - c).uv(u0, v0).color(particleRed, particleGreen, particleBlue, particleAlpha).uv2(light).endVertex();
    }

    @Override
    public int getBrightnessForRender(float partialTick) {
        if (kind == KuvaParticles.Kind.MIST || kind == KuvaParticles.Kind.SPLAT) {
            // 半吃光照：亮度不低于 8，夜里不会黑成剪影
            int l = super.getBrightnessForRender(partialTick);
            int block = Math.max(l & 0xFFFF, 0x80);
            int sky = Math.max((l >> 16) & 0xFFFF, 0x80);
            return (sky << 16) | block;
        }
        return FULL_BRIGHT;
    }

    public RenderType getRenderType() {
        return renderType;
    }

    // ==================== /particle 命令用的提供者 ====================

    /** 只给 {@code /particle kuvalich:kl_xxx} 调试用：按这种粒子的默认行为生成一个 */
    public static final class Provider implements IParticleFactory {
        private final KuvaSprites.SpriteSet sprites;
        private final KuvaParticles.Kind kind;

        public Provider(KuvaSprites.SpriteSet sprites, KuvaParticles.Kind kind) {
            this.sprites = sprites;
            this.kind = kind;
        }

        @Override
        public Particle createParticle(int particleID, World level, double x, double y, double z,
                                       double vx, double vy, double vz, int... args) {
            if (!(level instanceof WorldClient client)) {
                return null;
            }
            KuvaParticles.Builder b = KuvaParticles.defaults(kind, x, y, z).vel(vx, vy, vz);
            KuvaParticle p = new KuvaParticle(client, b, sprites);
            FxBudget.track(p);
            KuvaParticleRenderTypes.track(p);
            return p;
        }
    }
}
