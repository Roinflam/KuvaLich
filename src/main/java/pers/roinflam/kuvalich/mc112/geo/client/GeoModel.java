package pers.roinflam.kuvalich.mc112.geo.client;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import pers.roinflam.kuvalich.mc112.geo.AnimatableInstanceCache;
import pers.roinflam.kuvalich.mc112.geo.AnimatableManager;
import pers.roinflam.kuvalich.mc112.geo.AnimationState;
import pers.roinflam.kuvalich.mc112.geo.DataTickets;
import pers.roinflam.kuvalich.mc112.geo.GeoAnimatable;
import pers.roinflam.kuvalich.mc112.render.RenderType;
import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.core.IAnimatableModel;
import software.bernie.geckolib3.core.builder.Animation;
import software.bernie.geckolib3.core.event.predicate.AnimationEvent;
import software.bernie.geckolib3.file.AnimationFile;
import software.bernie.geckolib3.geo.exception.GeoModelException;

import javax.annotation.Nullable;
import java.util.Optional;

/**
 * 1.20.1 GeckoLib 4 {@code GeoModel} 的同名替身。业务模型照 4 的写法覆写三个资源位置、{@code getAnimation}、
 * {@code handleAnimations} / {@code setCustomAnimations}；计时照 4（实体按存活刻数加帧间插值），
 * 动画推进交给 GeckoLib 3 的处理器。
 */
public abstract class GeoModel<T extends GeoAnimatable> {

    private final Bridge bridge = new Bridge();
    private final AnimationProcessor<T> processor = new AnimationProcessor<>(this.bridge);
    @Nullable
    private software.bernie.geckolib3.geo.render.built.GeoModel currentRaw;
    @Nullable
    private BakedGeoModel currentModel;
    private double animTime;
    private double lastGameTickTime;
    private long lastRenderedInstance = -1;

    public abstract ResourceLocation getModelResource(T animatable);

    public abstract ResourceLocation getTextureResource(T animatable);

    public abstract ResourceLocation getAnimationResource(T animatable);

    public boolean crashIfBoneMissing() {
        return false;
    }

    public RenderType getRenderType(T animatable, ResourceLocation texture) {
        return RenderType.entityCutoutNoCull(texture);
    }

    public BakedGeoModel getBakedModel(ResourceLocation location) {
        software.bernie.geckolib3.geo.render.built.GeoModel raw =
                software.bernie.geckolib3.resource.GeckoLibCache.getInstance().getGeoModels().get(location);
        if (raw == null) {
            throw new GeoModelException(location, "Unable to find model");
        }
        if (raw != this.currentRaw) {
            this.currentModel = BakedGeoModel.of(raw);
            this.processor.setActiveModel(this.currentModel);
            this.currentRaw = raw;
        }
        return this.currentModel;
    }

    public Optional<GeoBone> getBone(String name) {
        return Optional.ofNullable(this.processor.getBone(name));
    }

    @Nullable
    public Animation getAnimation(T animatable, String name) {
        ResourceLocation location = getAnimationResource(animatable);
        AnimationFile file = software.bernie.geckolib3.resource.GeckoLibCache.getInstance().getAnimations().get(location);
        if (file == null) {
            throw new GeoModelException(location, "Unable to find animation file.");
        }
        return file.getAnimation(name);
    }

    public AnimationProcessor<T> getAnimationProcessor() {
        return this.processor;
    }

    /** GeckoLib 3 那边要的模型接口。 */
    public IAnimatableModel<T> gecko3() {
        return this.bridge;
    }

    public void handleAnimations(T animatable, long instanceId, AnimationState<T> animationState) {
        Minecraft mc = Minecraft.getMinecraft();
        AnimatableInstanceCache cache = animatable.getAnimatableInstanceCache();
        cache.bindModel(this.bridge);
        AnimatableManager<T> manager = cache.getManagerForId(instanceId);
        Double currentTick = animationState.getData(DataTickets.TICK);
        if (currentTick == null) {
            currentTick = animatable instanceof Entity ? (double) ((Entity) animatable).ticksExisted : RenderUtils.getCurrentTick();
        }
        float frameTime = mc.getRenderPartialTicks();
        if (manager.getFirstTickTime() == -1) {
            manager.startedAt(currentTick + frameTime);
        }
        double currentFrameTime = animatable instanceof Entity ? currentTick + frameTime : currentTick - manager.getFirstTickTime();
        boolean isReRender = !manager.isFirstTick() && currentFrameTime == manager.getLastUpdateTime();
        if (isReRender && instanceId == this.lastRenderedInstance) {
            return;
        }
        if (!mc.isGamePaused() || animatable.shouldPlayAnimsWhileGamePaused()) {
            manager.updatedAt(currentFrameTime);
            double lastUpdateTime = manager.getLastUpdateTime();
            this.animTime += lastUpdateTime - this.lastGameTickTime;
            this.lastGameTickTime = lastUpdateTime;
        }
        animationState.animationTick = this.animTime;
        this.lastRenderedInstance = instanceId;
        this.processor.preAnimationSetup(animatable, this.animTime);
        if (!this.processor.getModelRendererList().isEmpty()) {
            this.processor.tickAnimation(animatable, (int) instanceId, this.animTime, animationState,
                    software.bernie.geckolib3.resource.GeckoLibCache.getInstance().parser, crashIfBoneMissing());
            manager.finishFirstTick();
        }
        setCustomAnimations(animatable, instanceId, animationState);
    }

    public void setCustomAnimations(T animatable, long instanceId, AnimationState<T> animationState) {
    }

    /** 本模组的动画里没有表达式，这几项只是照 4 设上；世界没加载时（界面里画物品）调用方自己跳过。 */
    public void applyMolangQueries(T animatable, double animTime) {
        software.bernie.shadowed.eliotlash.molang.MolangParser parser = software.bernie.geckolib3.resource.GeckoLibCache.getInstance().parser;
        Minecraft mc = Minecraft.getMinecraft();
        parser.setValue("query.life_time", animTime / 20d);
        parser.setValue("query.actor_count", mc.world.loadedEntityList.size());
        parser.setValue("query.time_of_day", mc.world.getWorldTime() / 24000f);
        parser.setValue("query.moon_phase", mc.world.getMoonPhase());
        if (animatable instanceof Entity) {
            Entity entity = (Entity) animatable;
            Entity camera = mc.getRenderViewEntity();
            parser.setValue("query.distance_from_camera", camera == null ? 0 : camera.getDistance(entity));
            parser.setValue("query.is_on_ground", entity.onGround ? 1 : 0);
            parser.setValue("query.is_in_water", entity.isInWater() ? 1 : 0);
            parser.setValue("query.is_in_water_or_rain", entity.isWet() ? 1 : 0);
            if (entity instanceof EntityLivingBase) {
                EntityLivingBase living = (EntityLivingBase) entity;
                parser.setValue("query.health", living.getHealth());
                parser.setValue("query.max_health", living.getMaxHealth());
                parser.setValue("query.is_on_fire", living.isBurning() ? 1 : 0);
                parser.setValue("query.ground_speed", MathHelper.sqrt(living.motionX * living.motionX + living.motionZ * living.motionZ));
            }
        }
    }

    /**
     * 1.12.2：GeckoLib 3 换片时会把循环方式直接写进拿到的动画对象，交给它的每次都是浅拷贝，
     * 免得同一段动画在不同实体、不同控制器之间串了循环方式。
     */
    @Nullable
    static Animation copy(@Nullable Animation animation) {
        if (animation == null) {
            return null;
        }
        Animation copy = new Animation();
        copy.animationName = animation.animationName;
        copy.animationLength = animation.animationLength;
        copy.loop = animation.loop;
        copy.boneAnimations = animation.boneAnimations;
        copy.soundKeyFrames = animation.soundKeyFrames;
        copy.particleKeyFrames = animation.particleKeyFrames;
        copy.customInstructionKeyframes = animation.customInstructionKeyframes;
        return copy;
    }

    private final class Bridge implements IAnimatableModel<T> {

        @Override
        @SuppressWarnings({"unchecked", "rawtypes"})
        public void setLivingAnimations(T entity, Integer uniqueID, AnimationEvent customPredicate) {
            AnimationState<T> state = customPredicate instanceof AnimationState ? (AnimationState<T>) customPredicate
                    : new AnimationState<>(entity, 0, 0, Minecraft.getMinecraft().getRenderPartialTicks(), false);
            handleAnimations(entity, uniqueID, state);
        }

        @Override
        @SuppressWarnings("rawtypes")
        public software.bernie.geckolib3.core.processor.AnimationProcessor getAnimationProcessor() {
            return GeoModel.this.processor;
        }

        @Override
        @SuppressWarnings("unchecked")
        public Animation getAnimation(String name, IAnimatable animatable) {
            return copy(GeoModel.this.getAnimation((T) animatable, name));
        }

        @Override
        @SuppressWarnings("unchecked")
        public void setMolangQueries(IAnimatable animatable, double currentTick) {
            applyMolangQueries((T) animatable, currentTick);
        }
    }
}
