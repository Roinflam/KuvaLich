package pers.roinflam.kuvalich.compat.tacz;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.gun.AbstractGunItem;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.init.ModEntities;
import com.tacz.guns.item.ModernKineticGunScriptAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.api.item.builder.AttachmentItemBuilder;
import com.tacz.guns.resource.modifier.AttachmentPropertyManager;
import com.tacz.guns.util.AttachmentDataUtils;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import pers.roinflam.kuvalich.base.item.AbstractModule;
import pers.roinflam.kuvalich.init.KuvaLichItems;
import pers.roinflam.kuvalich.utils.KuvaIds;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.fx.KuvaCluster;
import pers.roinflam.kuvalich.fx.ZarrPattern;
import pers.roinflam.kuvalich.gametest.KuvaTestKit;
import pers.roinflam.kuvalich.init.KuvaLichEntities;
import pers.roinflam.kuvalich.mercy.MercyServer;
import pers.roinflam.kuvalich.module.weapon.WeaponModuleHandler;
import pers.roinflam.kuvalich.module.weapon.KuvaShot;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.module.weapon.panel.StackCounts;
import pers.roinflam.kuvalich.module.weapon.panel.WeaponPanelData;
import pers.roinflam.kuvalich.nemesis.KuvaArmory;
import pers.roinflam.kuvalich.nemesis.KuvaGun;
import pers.roinflam.kuvalich.utils.KuvaStackIO;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;
import pers.roinflam.kuvalich.utils.Reference;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipFile;

// 没装 TaCZ 时整组不登记，见 KuvaPackRegistrar；不挂 @GameTestHolder，命名空间写在各条 @GameTest 上
@PrefixGameTestTemplate(false)
public final class KuvaPackTests {
    @GameTest(template = "empty", templateNamespace = Reference.MOD_ID, batch = "kl_tacz_pack")
    public static void onlyKuvaBlastReplacesSmoke(GameTestHelper h) {
        var f = new KuvaCluster.Flashes();
        Vec3 origin = new Vec3(1.23456, 101.1, -380.647);
        Vec3 wire = new Vec3((float) origin.x, (float) origin.y, (float) origin.z);
        f.mark(1, 60, wire);
        h.assertTrue(!f.take(1, 60, origin.add(0, 0, 0.01)), "不应干扰附近另一场爆炸");
        h.assertTrue(f.take(1, 61, origin) && !f.take(1, 61, origin), "一个主爆只能替换一次烟雾");
        f.mark(1, 62, wire);
        h.assertTrue(!f.take(2, 62, origin), "换维度后不应保留记录");
        f.mark(2, 62, wire);
        h.assertTrue(!f.take(2, 64, origin), "过期的烟雾替换记录未清除");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Reference.MOD_ID, batch = "kl_tacz_pack")
    public static void beamHeatFollowsFireTime(GameTestHelper h) {
        var state = KuvaEnergyEvents.Beam.fire(200, null);
        h.assertTrue(Math.abs(state.scale() - 0.3F) < 0.0001, "首发热量错误");
        for (int tick = 202; tick <= 212; tick += 2) {
            state = KuvaEnergyEvents.Beam.fire(tick, state);
            var extra = KuvaEnergyEvents.Beam.fire(tick, state);
            h.assertTrue(state.equals(extra), "同一帧多重射击重复升温");
        }
        h.assertTrue(state.scale() == 1 && KuvaEnergyEvents.Beam.fire(228, state).scale() == 1,
                "升温或停火保温时间错误");
        h.assertTrue(Math.abs(KuvaEnergyEvents.Beam.fire(248, state).scale() - 0.65F) < 0.0001,
                "停火后应平滑衰减");
        h.assertTrue(KuvaEnergyEvents.Beam.fire(268, state).heat() == 0, "未冷却到初始值");
        h.succeed();
    }

    private static Husk dummy(ServerLevel level, Vec3 pos) {
        Husk husk = EntityType.HUSK.create(level);
        husk.moveTo(pos.x, pos.y, pos.z, 0, 0);
        husk.setNoAi(true);
        husk.setNoGravity(true);
        level.addFreshEntity(husk);
        return husk;
    }

    @GameTest(template = "empty", templateNamespace = Reference.MOD_ID, batch = "kl_tacz_energy")
    public static void chainKeepsTwoVisibleTargets(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = KuvaTestKit.player(h);
        Vec3 pos = player.position().add(0, 0, 1.0);
        Husk main = dummy(level, pos);
        Husk left = dummy(level, pos.add(-2, 0, 0));
        Husk right = dummy(level, pos.add(2, 0, 0));
        Husk hidden = dummy(level, pos.add(0, 0, 1.8));
        Husk third = dummy(level, pos.add(0, 0, -2.5));
        Vec3 origin = main.getBoundingBox().getCenter();
        BlockPos wall = BlockPos.containing(origin.add(0, 0, 1));
        var before = level.getBlockState(wall);
        level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        try {
            KuvaEnergyEvents.spread(level, origin, player, main, 9, 2, 3);
            h.assertTrue(left.getHealth() < left.getMaxHealth() && right.getHealth() < right.getMaxHealth(),
                    "未命中最近两名可见敌人");
            float first = left.getHealth();
            KuvaEnergyEvents.spread(level, origin, player, main, 9, 2, 3);
            h.assertTrue(main.getHealth() == main.getMaxHealth() && hidden.getHealth() == hidden.getMaxHealth(),
                    "重复命中起点或穿墙");
            h.assertTrue(first == left.getHealth() && third.getHealth() == third.getMaxHealth(),
                    "冷却期内不应重复伤害或换到第三名敌人");
        } finally {
            level.setBlockAndUpdate(wall, before);
        }
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Reference.MOD_ID, batch = "kl_tacz_energy")
    public static void clusterReturnsAfterMainHit(GameTestHelper h) {
        ServerPlayer player = KuvaTestKit.player(h);
        Husk center = dummy(h.getLevel(), player.position().add(0, 0, 1.5));
        center.hurt(player.damageSources().playerAttack(player), 5);
        center.setDeltaMovement(Vec3.ZERO);
        float start = center.getHealth();
        Vec3 origin = center.getBoundingBox().getCenter();
        int pattern = 73;
        for (int i = 0; i < 3; i++) pattern = KuvaCluster.withReach(pattern, i, i / 2.0);
        for (int i = 0; i < 3; i++) {
            double ratio = KuvaCluster.destination(origin, pattern, i).distanceTo(origin)
                    / KuvaCluster.offset(pattern, i).length();
            h.assertTrue(Math.abs(ratio - i / 2.0) < 0.016, "次爆距离打包错误");
        }
        KuvaEnergyEvents.split(h.getLevel(), origin, player, 3);
        h.runAfterDelay(10, () -> h.assertTrue(start == center.getHealth(), "子弹落地前就触发伤害"));
        h.runAfterDelay(22, () -> {
            h.assertTrue(center.getHealth() < start, "最后的次爆没有命中主目标");
            h.succeed();
        });
    }

    @AfterBatch(batch = "kl_tacz_energy")
    public static void cleanup(ServerLevel level) {
        KuvaTestKit.afterBatch(level);
    }

    private static JsonObject gunResource(ZipFile zip, String name) throws IOException {
        var entry = zip.getEntry("assets/kuvalich/" + name + ".json");
        if (entry == null) throw new IOException("缺少枪包资源 " + name);
        try (var reader = new InputStreamReader(zip.getInputStream(entry), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static void checkMovingParts(GameTestHelper h, ZipFile zip) throws IOException {
        var twins = gunResource(zip, "animations/kuva_twin_stubbas.animation").getAsJsonObject("animations");
        var right = twins.getAsJsonObject("shoot").getAsJsonObject("bones");
        var left = twins.getAsJsonObject("shoot_pair").getAsJsonObject("bones");
        h.assertTrue(right.has("kick_right") && left.has("kick_left")
                        && right.keySet().stream().noneMatch(left::has), "双持开火不能牵动另一侧");
        var model = gunResource(zip, "geo_models/gun/kuva_twin_stubbas_geo");
        var bones = model.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones");
        var parents = new java.util.HashMap<String, String>();
        for (var part : bones) {
            JsonObject bone = part.getAsJsonObject();
            if (bone.has("parent")) parents.put(bone.get("name").getAsString(), bone.get("parent").getAsString());
        }
        h.assertTrue("pair_drive".equals(parents.get("kuva_left_muzzle"))
                        && "drive".equals(parents.get("muzzle_flash")), "双持的火光需跟随各自枪身");
        var hek = gunResource(zip, "animations/kuva_hek.animation").getAsJsonObject("animations");
        var empty = hek.getAsJsonObject("static_bolt_caught").getAsJsonObject("bones");
        h.assertTrue(!empty.has("signet") && !empty.has("tail_l") && !empty.has("tail_r"), "打空不能收缩尾管");
        for (var clip : List.of("reload_empty", "reload_tactical")) {
            var parts = hek.getAsJsonObject(clip).getAsJsonObject("bones");
            for (var tail : List.of("tail_l", "tail_r")) {
                var motion = parts.getAsJsonObject(tail);
                h.assertTrue(motion != null && !motion.has("scale") && motion.has("rotation"),
                        "尾管应在装填时转动并保持尺寸 " + clip);
            }
        }
    }

    @GameTest(template = "empty", templateNamespace = Reference.MOD_ID, batch = "kl_tacz_pack")
    public static void installDisableRestoreAndProtect(GameTestHelper h) throws IOException {
        Path root = Files.createTempDirectory("kl-pack-");
        Path config = root.resolve("config");
        Path packs = root.resolve("tacz");
        Path archive = packs.resolve("kuvalich-bundled.zip");
        Path option = config.resolve("kuvalich-tacz.properties");
        try {
            h.assertTrue(KuvaPackInstaller.sync(config, packs), "枪包默认应开启");
            try (ZipFile zip = new ZipFile(archive.toFile())) {
                checkMovingParts(h, zip);
                h.assertTrue(zip.getEntry("gunpack.meta.json") != null, "缺少枪包元数据");
                h.assertTrue(zip.stream().noneMatch(e -> !e.isDirectory() && e.getName().startsWith("data/kuvalich/recipe/gun/")),
                        "工作台仍可绕过玄骸奖励");
                h.assertTrue(zip.stream().filter(e -> e.getName().startsWith("data/kuvalich/recipe/ammo/"))
                        .filter(e -> !e.isDirectory()).count() == 2, "主副补给配方不全");
            }
            byte[] original = Files.readAllBytes(archive);
            var timestamp = Files.getLastModifiedTime(archive);
            KuvaPackInstaller.sync(config, packs);
            h.assertTrue(timestamp.equals(Files.getLastModifiedTime(archive)), "重复启动不应重写");
            Files.writeString(option, "enableBundledGunPack=false\n");
            h.assertTrue(!KuvaPackInstaller.sync(config, packs) && Files.notExists(archive), "关闭后仍被扫描");
            Files.writeString(option, "enableBundledGunPack=true\n");
            h.assertTrue(KuvaPackInstaller.sync(config, packs) && Arrays.equals(original, Files.readAllBytes(archive)),
                    "重新开启未恢复原包");
            Path saved = packs.resolve("kuvalich-bundled.zip.disabled");
            Path extra = packs.resolve("kuvalich-bundled.zip.1.disabled");
            Files.writeString(option, "enableBundledGunPack=false\n");
            KuvaPackInstaller.sync(config, packs);
            Files.writeString(saved, "custom-backup");
            Files.writeString(option, "enableBundledGunPack=true\n");
            h.assertTrue(KuvaPackInstaller.sync(config, packs) && Arrays.equals(original, Files.readAllBytes(archive)),
                    "自定义备份不应当作原包恢复");
            Files.writeString(option, "enableBundledGunPack=false\n");
            h.assertTrue(!KuvaPackInstaller.sync(config, packs) && Files.notExists(archive)
                    && Arrays.equals(original, Files.readAllBytes(extra)), "旧备份阻止了再次停用");
            Files.writeString(option, "enableBundledGunPack=true\n");
            h.assertTrue(KuvaPackInstaller.sync(config, packs) && Files.notExists(extra)
                    && Files.readString(saved).equals("custom-backup"), "恢复时不应移动自定义备份");
            Files.writeString(archive, "custom");
            KuvaPackInstaller.sync(config, packs);
            h.assertTrue(Files.readString(archive).equals("custom"), "覆盖了同名自定义包");
        } finally {
            Files.deleteIfExists(archive);
            Files.deleteIfExists(packs.resolve("kuvalich-bundled.zip.1.disabled"));
            Files.deleteIfExists(packs.resolve("kuvalich-bundled.zip.disabled"));
            Files.deleteIfExists(packs.resolve(".kuvalich-bundled.zip.sha256"));
            Files.deleteIfExists(option);
            Files.deleteIfExists(config);
            Files.deleteIfExists(packs);
            Files.deleteIfExists(root);
        }
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Reference.MOD_ID, batch = "kl_tacz_pack")
    public static void zarrBlastIgnoresOnlyItsOwnVolley(GameTestHelper h) {
        var level = h.getLevel();
        var player = KuvaTestKit.player(h);
        var target = EntityType.HUSK.create(level);
        var first = ModEntities.BULLET.get().create(level);
        var sibling = ModEntities.BULLET.get().create(level);
        var next = ModEntities.BULLET.get().create(level);
        var other = ModEntities.BULLET.get().create(level);
        var unmarked = ModEntities.BULLET.get().create(level);
        for (var b : List.of(first, sibling, next, unmarked)) b.setOwner(player);
        other.setOwner(target);
        var affected = new ArrayList<net.minecraft.world.entity.Entity>(List.of(player, target, sibling, next, other, unmarked));
        ZarrShell.excludeSiblings(first, affected);
        h.assertTrue(affected.size() == 6, "无分组的主炮不应影响爆炸名单");
        for (var b : List.of(first, sibling, other)) ((ZarrShell) b).kuvalich$setVolley(new ZarrShell.Salvo(first.getUUID(), b == first ? 0 : 1, 2));
        ((ZarrShell) next).kuvalich$setVolley(new ZarrShell.Salvo(next.getUUID(), 0, 1));
        ZarrShell.excludeSiblings(first, affected);
        h.assertTrue(affected.equals(List.of(player, target, next, other, unmarked)),
                "同发主炮之外的弹体、射手和目标必须保留");
        h.succeed();
    }

    // 真开枪要先让射手拿枪初始化 TaCZ 缓存，这里只要子弹记着是哪把赤毒枪
    private static com.tacz.guns.entity.EntityKineticBullet kuvaBullet(ServerLevel level, LivingEntity owner,
                                                                     net.minecraft.world.item.ItemStack gun) {
        var bullet = ModEntities.BULLET.get().create(level);
        bullet.setOwner(owner);
        try {
            var field = bullet.getClass().getDeclaredField("kuvalich$weapon");
            field.setAccessible(true);
            field.set(bullet, gun.copy());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return bullet;
    }

    @GameTest(template = "empty", templateNamespace = Reference.MOD_ID, batch = "kl_tacz_pack")
    public static void ownBlastSparesShooterAndMount(GameTestHelper h) {
        if (!KuvaArmory.gunsEnabled()) {
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        ServerPlayer player = KuvaTestKit.player(h);
        player.setInvulnerable(true);
        Vec3 start = player.position();
        Vec3 center = start.add(1.2, 0.6, 0);
        var mount = EntityType.HORSE.create(level);
        mount.moveTo(player.getX(), player.getY(), player.getZ(), 0, 0);
        mount.setNoAi(true);
        mount.setNoGravity(true);
        level.addFreshEntity(mount);
        player.startRiding(mount, true);
        Husk husk = dummy(level, center.add(1.2, -0.6, 0));

        var gun = KuvaArmory.reward(KuvaArmory.ZARR, "impact", 1);
        var bullet = kuvaBullet(level, player, gun);
        h.assertTrue(KuvaGun.of(KuvaShot.weapon(bullet)) == KuvaGun.ZARR, "子弹没有记下赤毒沙皇");

        player.setDeltaMovement(Vec3.ZERO);
        mount.setDeltaMovement(Vec3.ZERO);
        husk.setDeltaMovement(Vec3.ZERO);
        float hp = husk.getHealth();
        com.tacz.guns.util.ExplodeUtil.createExplosion(player, bullet, 10, 6, true, false, center);
        h.assertTrue(player.getDeltaMovement().equals(Vec3.ZERO), "射手被自己的爆炸击退");
        h.assertTrue(mount.getDeltaMovement().equals(Vec3.ZERO), "坐骑被射手的爆炸击退");
        h.assertTrue(husk.getDeltaMovement().horizontalDistance() > 0.05, "旁边的怪没有被击退");
        h.assertTrue(husk.getHealth() < hp, "旁边的怪没有受伤");

        // 换成别人的爆炸，同样站位的射手照常被掀开
        player.stopRiding();
        player.moveTo(start.x, start.y, start.z, 0, 0);
        player.setDeltaMovement(Vec3.ZERO);
        var other = kuvaBullet(level, husk, gun);
        com.tacz.guns.util.ExplodeUtil.createExplosion(husk, other, 10, 6, true, false, center);
        h.assertTrue(player.getDeltaMovement().length() > 0.05, "别人的爆炸也不击退这名玩家了");
        h.succeed();
    }

    // 数据包把枪伤害放大很多倍时，击退不能跟着放大
    @GameTest(template = "empty", templateNamespace = Reference.MOD_ID, batch = "kl_tacz_pack")
    public static void blastPushIgnoresDamage(GameTestHelper h) {
        if (!KuvaArmory.gunsEnabled()) {
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        ServerPlayer player = KuvaTestKit.player(h);
        player.setInvulnerable(true);
        // 1.21 的测试场四周有屏障，靶子放远了会被挡住
        Vec3 center = player.position().add(1.2, 0.6, 0);
        var gun = KuvaArmory.reward(KuvaArmory.ZARR, "impact", 1);
        float[] damage = {112.6F, 11260F};
        double[] speed = new double[damage.length];
        for (int i = 0; i < damage.length; i++) {
            Husk husk = dummy(level, center.add(1.2, -0.6, 0));
            husk.setInvulnerable(true);
            husk.setDeltaMovement(Vec3.ZERO);
            var bullet = kuvaBullet(level, player, gun);
            try {
                var type = com.tacz.guns.entity.EntityKineticBullet.class;
                var dmg = type.getDeclaredField("explosionDamage");
                dmg.setAccessible(true);
                dmg.setFloat(bullet, damage[i]);
                var radius = type.getDeclaredField("explosionRadius");
                radius.setAccessible(true);
                radius.setFloat(bullet, 7F);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            com.tacz.guns.util.ExplodeUtil.createExplosion(player, bullet, damage[i], 7, true, false, center);
            speed[i] = husk.getDeltaMovement().length();
            husk.discard();
        }
        h.assertTrue(speed[0] > 0.05, "默认伤害的爆炸没有击退");
        h.assertTrue(Math.abs(speed[1] - speed[0]) < 1e-3 * speed[0],
                "击退随伤害变了：" + speed[0] + " → " + speed[1]);
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Reference.MOD_ID, batch = "kl_tacz_pack")
    public static void multishotAndBlastScale(GameTestHelper h) {
        h.assertTrue(Math.abs(KuvaCluster.childDamage(46) - 6.9F) < 1e-4F && Math.abs(KuvaCluster.childDamage(69) - 10.35F) < 1e-4F,
                "子爆应跟随主爆伤害");
        for (var facing : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            Vec3 normal = Vec3.atLowerCornerOf(facing.getNormal());
            for (int seed = 0; seed < 256; seed++) {
                int fan = KuvaCluster.withRadius(KuvaCluster.wallFan(seed, normal), 10.5F);
                for (int i = 0; i < KuvaCluster.COUNT; i++) {
                    fan = KuvaCluster.withReach(fan, i, 1);
                    h.assertTrue(KuvaCluster.destination(Vec3.ZERO, fan, i).dot(normal) > 0.75,
                            "贴墙的子爆未朝可见侧散开");
                }
                h.assertTrue(KuvaCluster.radius(fan) == 10.5F, "墙面标志影响了爆炸半径");
            }
        }
        for (int i = 0; i < 100; i++) {
            double roll = (i + .5) / 100.0;
            h.assertTrue(KuvaGunItems.projectiles(1, .5F, roll) == (i < 50 ? 2 : 1), "单发多重概率错误");
            h.assertTrue(KuvaGunItems.projectiles(10, .5F, roll) == 15, "弹幕多重应按十枚分别计算");
            h.assertTrue(KuvaGunItems.projectiles(10, 1F, roll) == 20, "整倍弹幕异常");
        }
        for (float r : new float[]{7F, 10.5F, 14F}) {
            int pattern = KuvaCluster.withRadius(101, r);
            for (int i = 0; i < 3; i++) pattern = KuvaCluster.withReach(pattern, i, (i + 1) / 3D);
            h.assertTrue(KuvaCluster.radius(pattern) == r, "次爆的落点覆盖了范围");
            h.assertTrue(Math.abs(KuvaCluster.childRadius(r) * 7 - r * 3) < .001, "子母范围不同步");
        }
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Reference.MOD_ID, batch = "kl_tacz_pack")
    public static void zarrSalvoSeparatesThreeFragmentsPerShell(GameTestHelper h) {
        Vec3 center = new Vec3(-17.2, 103.28, -8.5);
        for (int count = 1; count <= 4; count++) {
            for (float radius : new float[]{7, 8.68F, 16.8F, 21}) {
                List<Vec3> impacts = new ArrayList<>();
                boolean[] times = new boolean[22];
                for (int shell = 0; shell < count; shell++) {
                    ZarrPattern fan = ZarrPattern.start(radius, 251, shell, count, null);
                    for (int i = 0; i < 3; i++) {
                        fan = fan.withReach(i, 1).withFloor(i, center.y, 100);
                    }
                    ZarrPattern shown = new ZarrPattern(fan.ground(), fan.fan());
                    h.assertTrue(Math.abs(radius - shown.radius()) < .0006, "子弹落差覆盖了小数半径");
                    for (int i = 0; i < 3; i++) {
                        Vec3 to = shown.destination(center, i);
                        h.assertTrue(Math.abs(to.y - 100.0625) < 1e-6, "子弹悬空");
                        h.assertTrue(Math.abs(to.subtract(center).horizontalDistance() - ZarrPattern.spread(i, radius)) < .001,
                                "实际分裂距离与范围卡不符");
                        for (Vec3 other : impacts) {
                            h.assertTrue(to.distanceTo(other) > 2.8 * radius / 7, "同发子弹落点重叠");
                        }
                        impacts.add(to);
                        int tick = shown.ticks(i);
                        h.assertTrue(tick >= 11 && tick <= 21 && shown.rise(i) > 1, "落地时序或抛高错误");
                        h.assertTrue(i == 0 || shown.rise(i) > shown.rise(i - 1), "高低弧没有错开");
                        times[tick] = true;
                    }
                }
                int distinct = 0;
                for (boolean hit : times) if (hit) distinct++;
                h.assertTrue(distinct >= count * 3 - 1, "多重射击的落地时刻堆在一起");
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Reference.MOD_ID, batch = "kl_tacz_pack")
    public static void zarrWallFanKeepsStopsAndFloorHeights(GameTestHelper h) {
        Vec3 origin = new Vec3(2.5, -15.5, 0);
        for (Vec3 normal : List.of(new Vec3(1, 0, 0), new Vec3(-1, 0, 0), new Vec3(0, 0, 1), new Vec3(0, 0, -1))) {
            for (int n = 0; n < 4; n++) {
                ZarrPattern fan = ZarrPattern.start(16.8F, 255, n, 4, normal);
                for (int i = 0; i < 3; i++) {
                    fan = fan.withReach(i, (i + 1) / 3.0).withFloor(i, origin.y, -16 - i * 2.5);
                }
                for (int i = 0; i < 3; i++) {
                    Vec3 dst = fan.destination(origin, i);
                    Vec3 delta = dst.subtract(origin);
                    h.assertTrue(delta.dot(normal) > 0, "沙皇子弹穿入墙内");
                    h.assertTrue(Math.abs(dst.y + 16 + i * 2.5 - .0625) < 1e-6, "斜坡落差相互覆盖");
                    double reach = delta.horizontalDistance() / ZarrPattern.spread(i, 16.8F);
                    h.assertTrue(reach <= (i + 1) / 3.0 + 1e-6 && reach > (i + 1) / 3.0 - .008, "子弹穿过了障碍");
                }
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Reference.MOD_ID, batch = "kl_tacz_pack")
    public static void radiusReachesEveryFragment(GameTestHelper h) {
        for (float r : new float[]{7F, 8.68F, 10.5F, 14F, 16.1F, 21F}) {
            int bits = KuvaCluster.withRadius(109, r);
            int action = KuvaCluster.effect(bits, r);
            bits = KuvaCluster.wallFan(bits, new Vec3(-1, 0, 0));
            for (int i = 0; i < 3; i++) {
                bits = KuvaCluster.withReach(bits, i, 1);
                float shown = KuvaCluster.radius(bits, action);
                Vec3 point = KuvaCluster.destination(Vec3.ZERO, bits, i, shown);
                double distance = point.horizontalDistance();
                h.assertTrue(point.x < 0 && Math.abs(distance - KuvaCluster.spread(i, 7) * r / 7) < .0007,
                        "子弹散开距离与显示不一致 " + r);
                h.assertTrue(Math.abs(shown - r) < .0006 && Math.abs(KuvaCluster.childRadius(shown) - 3 * r / 7) < .001,
                        "小数或大半径被截断");
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Reference.MOD_ID, batch = "kl_tacz_pack")
    public static void nativeStatsDoNotRerollGear(GameTestHelper h) {
        if (!KuvaArmory.gunsEnabled()) { h.succeed(); return; }
        var gun = KuvaArmory.stack(KuvaArmory.ZARR);
        KuvaItemData.update(gun, tag -> tag.putInt("GunCurrentAmmoCount", 2));
        h.assertTrue(KuvaArmory.completeElement(gun, 127, 15, 15) && KuvaWeaponUtil.hasType(gun), "未补齐旧枪");
        var element = KuvaWeaponUtil.getType(gun);
        h.assertTrue(!KuvaArmory.completeElement(gun, 128, 22, 22)
                && KuvaWeaponUtil.getNumber(gun) == 15 && element.equals(KuvaWeaponUtil.getType(gun))
                && KuvaItemData.getInt(gun, "GunCurrentAmmoCount", 0) == 2, "重新掷出了元素或还原了弹药");
        KuvaItemData.update(gun, tag -> tag.remove("kuvalich_weaponModules"));
        h.assertTrue(!WeaponModuleHandler.hasBase(gun) && Math.abs(WarframeTaczBridge.panel(gun, null).status() - .31) < .0001,
                "旧枪未补齐时应回退到炮击基础属性");
        h.assertTrue(KuvaArmory.completeElement(gun, 129, 30, 30) && WeaponModuleHandler.hasBase(gun)
                && KuvaWeaponUtil.getNumber(gun) == 15 && element.equals(KuvaWeaponUtil.getType(gun))
                && KuvaItemData.getInt(gun, "GunCurrentAmmoCount", 0) == 2, "旧枪只应补面板");
        KuvaItemData.update(gun, tag -> tag.putString("GunFireMode", "BURST"));
        var stats = WarframeTaczBridge.panel(gun, null);
        h.assertTrue(Math.abs(stats.critical() - .37) < .0001 && Math.abs(stats.status() - .097) < .0001
                && stats.criticalDamage() == 2.5 && Math.abs(stats.scale() - 1.15) < .001, "弹幕没有切换暴击和触发");
        var beam = KuvaArmory.reward(KuvaArmory.NUKOR, "radiation", 22);
        var base = WarframeTaczBridge.panel(beam, null);
        h.assertTrue(base.critical() == .07 && base.criticalDamage() == 5 && base.status() == .5,
                "持续光束属性错误");
        KuvaItemData.updateSub(beam, "kuvalich_weaponModules", tag -> tag.putDouble("triggerChance", .19));
        h.assertTrue(!KuvaArmory.completeElement(beam, 130, 30, 30)
                && WarframeTaczBridge.panel(beam, null).status() == .19, "覆盖了已有触发词条");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Reference.MOD_ID, batch = "kl_tacz_energy")
    public static void independentAreaHitsKeepOtherCooldowns(GameTestHelper h) {
        ServerPlayer player = KuvaTestKit.player(h);
        var dummy = dummy(h.getLevel(), player.position().add(1, 0, 0));
        var normal = player.damageSources().explosion(null, player);
        var strike = new KuvaShot.Hit(normal, true);
        dummy.hurt(strike, 2);
        float once = dummy.getHealth();
        dummy.hurt(strike, 2);
        float twice = dummy.getHealth();
        h.assertTrue(twice < once && twice > 0 && dummy.invulnerableTime > 0, "同刻后续伤害丢失");
        dummy.hurt(normal, 1);
        h.assertTrue(dummy.getHealth() == twice, "影响了其他来源的受击冷却");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Reference.MOD_ID, batch = "kl_tacz_pack")
    public static void kohmTakesTwelveShots(GameTestHelper h) {
        if (!KuvaArmory.gunsEnabled()) { h.succeed(); return; }
        var gun = KuvaArmory.stack(KuvaGun.KOHM.index);
        var player = KuvaTestKit.player(h);
        var api = new ModernKineticGunScriptAPI();
        api.setItemStack(gun);
        api.setShooter(player);
        api.setDataHolder(IGunOperator.fromLivingEntity(player).getDataHolder());
        h.assertTrue(api.getHeatMax() == 11, "寇恩满速档错误");
        long last = Long.MAX_VALUE;
        for (int step = 0; step <= 11; step++) {
            api.setHeatAmount(step);
            long interval = api.getShootInterval() + 5;
            h.assertTrue(interval < last && (step == 11 ? interval == 240 : interval > 240),
                    "寇恩提前到达上限 " + step + " / " + interval);
            if (step == 0) h.assertTrue(interval == 1200, "寇恩首发速度错误");
            last = interval;
        }
        h.assertTrue(!IGun.getIGunOrNull(gun).isOverheatLocked(gun), "满速不应锁定");
        h.succeed();
    }

    private static List<ItemEntity> drops(LivingEntity victim, DamageSource source) {
        var drops = new ArrayList<ItemEntity>();
        NeoForge.EVENT_BUS.post(new LivingDropsEvent(victim, source, drops, true));
        return drops;
    }

    @GameTest(template = "empty", templateNamespace = Reference.MOD_ID, batch = "kl_tacz_pack")
    public static void ammoUsesKillingBlow(GameTestHelper h) {
        if (!KuvaArmory.gunsEnabled()) { h.succeed(); return; }
        var level = h.getLevel();
        var player = KuvaTestKit.player(h);
        var bullet = ModEntities.BULLET.get().create(level);
        bullet.setOwner(player);
        var shot = level.damageSources().mobProjectile(bullet, player);
        var melee = level.damageSources().playerAttack(player);
        var lich = KuvaLichEntities.KUVA_MASTER.get().create(level);
        var thrall = KuvaLichEntities.KUVA_SLAVE.get().create(level);
        var larvling = KuvaLichEntities.KUVA_LARVLING.get().create(level);
        var loot = level.getGameRules().getRule(GameRules.RULE_DOMOBLOOT);
        boolean previous = loot.get();
        try {
            loot.set(false, level.getServer());
            h.assertTrue(drops(lich, shot).isEmpty(), "关掉战利品后仍有补给");
            loot.set(true, level.getServer());
            h.assertTrue(drops(lich, melee).isEmpty() && drops(lich, level.damageSources().generic()).isEmpty()
                    && drops(EntityType.HUSK.create(level), shot).isEmpty(), "错误归属了击杀");
            h.assertTrue(drops(lich, shot).size() == 1, "普通 TaCZ 子弹应当有一组补给");
            MercyServer.enterDowned(lich, shot);
            var saved = new CompoundTag();
            lich.addAdditionalSaveData(saved);
            lich.resetMercy();
            h.assertTrue(!lich.wasDownedByGun(), "复位后残留击倒记录");
            lich.readAdditionalSaveData(saved);
            h.assertTrue(lich.wasDownedByGun(), "读档丢失击倒记录");
            lich.setMercyFinishing(true);
            h.assertTrue(drops(lich, melee).size() == 1, "处决未按击倒来源给补给");
            lich.resetMercy();
            MercyServer.enterDowned(lich, melee);
            lich.setMercyFinishing(true);
            h.assertTrue(drops(lich, melee).isEmpty(), "沿用了上次击倒来源");
            lich.resetMercy();
            lich.markDemo();
            h.assertTrue(drops(lich, shot).isEmpty(), "演示目标不应掉补给");
            for (var creature : List.of(thrall, larvling)) {
                boolean primary = false, secondary = false, missed = false;
                var rng = net.minecraft.util.RandomSource.create(723L);
                for (int i = 0; i < 64; i++) {
                    long seed = rng.nextLong();
                    creature.getRandom().setSeed(seed);
                    var expected = net.minecraft.util.RandomSource.create(seed);
                    var result = drops(creature, shot);
                    h.assertTrue(result.size() == (expected.nextInt(4) == 0 ? 1 : 0), "补给概率错误");
                    if (result.isEmpty()) { missed = true; continue; }
                    var stack = result.get(0).getItem();
                    h.assertTrue(KuvaArmory.ammoStack(stack), "掉落的不是赤毒弹药");
                    boolean main = KuvaGunItems.PRIMARY_AMMO.toString().equals(KuvaItemData.getString(stack, "AmmoId", ""));
                    int count = stack.getCount();
                    h.assertTrue(main ? count >= 4 && count <= 8 : count >= 12 && count <= 24, "弹药数量错误");
                    primary |= main;
                    secondary |= !main;
                }
                h.assertTrue(primary && secondary && missed, "主弹、副弹、空掉落均应可达");
            }
        } finally {
            loot.set(previous, level.getServer());
        }
        h.succeed();
    }

    // 多重射击挂在 TaCZ 的私有方法上、require = 0，注入落空不会报错，这里直接读一次弹丸数确认挂上了
    @GameTest(template = "empty", templateNamespace = Reference.MOD_ID, batch = "kl_tacz_pack")
    public static void volleyPassesBulletAmountHook(GameTestHelper h) throws ReflectiveOperationException {
        if (!ModList.get().isLoaded("tacz")) {
            h.succeed();
            return;
        }
        ServerPlayer player = KuvaTestKit.player(h);
        var gun = KuvaArmory.stack(KuvaGun.HEK.index);
        var api = new ModernKineticGunScriptAPI();
        api.setItemStack(gun);
        api.setShooter(player);
        api.setDataHolder(IGunOperator.fromLivingEntity(player).getDataHolder());
        var read = ModernKineticGunScriptAPI.class.getDeclaredMethod("modifyProperty", String.class, Class.class, Object.class);
        read.setAccessible(true);
        WarframeTaczBridge.clearOriginalBulletAmount();
        h.assertTrue(Integer.valueOf(7).equals(read.invoke(api, "bullet_amount", Integer.class, 7))
                && WarframeTaczBridge.getOriginalBulletAmount() == 7, "弹丸数注入没有生效");
        IGun.getIGunOrNull(gun).setFireMode(gun, FireMode.BURST);
        h.assertTrue(Integer.valueOf(28).equals(read.invoke(api, "bullet_amount", Integer.class, 7))
                && WarframeTaczBridge.getOriginalBulletAmount() == 7, "海克齐射没有打出四份弹丸");
        WarframeTaczBridge.clearOriginalBulletAmount();
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Reference.MOD_ID, batch = "kl_tacz_pack")
    public static void brammaChargeCycle(GameTestHelper h) {
        var draw = new BrammaPull();
        var hold = BrammaPull.Step.HOLD;
        var loose = BrammaPull.Step.LOOSE;
        var drop = BrammaPull.Step.DROP;
        h.assertTrue(draw.begin(0, 0) && draw.step(150, true) == hold && draw.step(199, false) == drop, "没拉到一半松手应当收弓");
        draw.cancel();
        h.assertTrue(draw.begin(800, 0) && !draw.begin(1000, 0) && draw.fraction(1000) == .5f, "重复按下重置了拉弦");
        h.assertTrue(draw.step(1010, false) == hold && draw.step(1100, true) == hold && draw.step(1200, true) == loose, "过半松手没有自己拉满放出");
        h.assertTrue(!draw.late(1800) && draw.late(1801), "蓄满后的等待时长不对");
        draw.cancel();
        h.assertTrue(draw.step(1900, false) == drop && draw.begin(1300, 0) && draw.step(9000, true) == hold && draw.step(9001, false) == loose, "满蓄没有保持");
        draw.cancel();
        h.assertTrue(!draw.begin(9300, -1), "射速归零仍可拉弦");
        h.assertTrue(draw.begin(9500, 1) && draw.step(9632, false) == hold && draw.step(9633, false) == loose, "射速加成没有按两倍缩短蓄力");
        draw.cancel();
        h.assertTrue(draw.begin(9800, -.5f) && draw.fraction(13799) < 1, "减速后的蓄力过短");
        h.succeed();
    }

    // 弹匣上限要按拿枪的人算：别人刚刷新过枪的属性，不能把他的副手卡算进来，也不能把自己的漏掉
    @GameTest(template = "empty", templateNamespace = Reference.MOD_ID, batch = "kl_tacz_pack")
    public static void magazineCountsItsOwnHolder(GameTestHelper h) {
        if (!ModList.get().isLoaded("tacz")) {
            h.succeed();
            return;
        }
        ServerPlayer carded = KuvaTestKit.player(h), plain = KuvaTestKit.player(h);
        var card = new ItemStack(KuvaLichItems.ITEM_PRIME_MODULE.get());
        AbstractModule.addAttributes(card, "magazine_size", .5F);
        var charm = new ItemStack(Items.STICK);
        KuvaItemData.updateSub(charm, "kuvalich_weaponModules", tag -> {
            var list = new ListTag();
            list.add(KuvaStackIO.save(card, h.getLevel().registryAccess()));
            tag.put("modules", list);
            tag.putDouble("damage", 1);
        });
        carded.setItemInHand(InteractionHand.OFF_HAND, charm);
        for (var player : List.of(carded, plain)) {
            var gun = KuvaArmory.reward(KuvaGun.TWIN_STUBBAS.index, "fire", 23);
            player.setItemInHand(InteractionHand.MAIN_HAND, gun);
        }
        for (var other : List.of(plain, carded)) {
            AttachmentPropertyManager.postChangeEvent(other, other.getMainHandItem());
            h.assertTrue(WarframeTaczBridge.getCacheContextShooter() == null, "刷新完属性还攥着射手");
            int with = capacity(carded), without = capacity(plain);
            h.assertTrue(without == KuvaGun.TWIN_STUBBAS.capacity, "没插卡的人弹匣变成了 " + without);
            h.assertTrue(with > without, "副手的弹匣卡没有算进去：" + with);
            var gun = carded.getMainHandItem();
            var item = (AbstractGunItem) gun.getItem();
            item.setCurrentAmmoCount(gun, without);
            item.setDummyAmmoAmount(gun, 999);
            h.assertTrue(item.canReload(carded, gun), "没装满却不让换弹");
            item.setCurrentAmmoCount(gun, with);
            h.assertTrue(!item.canReload(carded, gun), "已经满了还能换弹");
        }
        var probe = new AttachmentProbe();
        NeoForge.EVENT_BUS.register(probe);
        WarframeTaczBridge.setCacheContextGunItem(carded.getMainHandItem());
        try {
            WarframeTaczBridge.asShooter(carded, () -> {
                AttachmentPropertyManager.postChangeEvent(plain, plain.getMainHandItem());
                h.assertTrue(probe.shooter == plain && probe.gun == plain.getMainHandItem(), "配件事件读错了持枪者或武器");
                h.assertTrue(WarframeTaczBridge.getCacheContextShooter() == carded, "嵌套刷新后射手变了");
                h.assertTrue(WarframeTaczBridge.getCacheContextGunItem() == carded.getMainHandItem(), "嵌套刷新后枪变了");
                return 0;
            });
        } finally {
            WarframeTaczBridge.clearCacheContext();
            NeoForge.EVENT_BUS.unregister(probe);
        }
        int expected = capacity(carded);
        var refit = KuvaArmory.reward(KuvaGun.TWIN_STUBBAS.index, "fire", 23);
        carded.setItemInHand(InteractionHand.MAIN_HAND, refit);
        carded.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        var item = (AbstractGunItem) refit.getItem();
        h.assertTrue(carded.isCreative() && !item.useDummyAmmo(refit), "换装测试必须走创造模式装填");
        item.dropAllAmmo(carded, refit);
        h.assertTrue(item.getCurrentAmmoCount(refit) == expected, "换装后没算副手的弹匣卡");
        h.assertTrue(WarframeTaczBridge.getCacheContextShooter() == null, "换装后残留射手");
        h.succeed();
    }

    public static final class AttachmentProbe {
        private net.minecraft.world.entity.LivingEntity shooter;
        private ItemStack gun;

        @net.neoforged.bus.api.SubscribeEvent
        public void onChange(com.tacz.guns.api.event.common.AttachmentPropertyEvent event) {
            shooter = WarframeTaczBridge.getCacheContextShooter();
            gun = WarframeTaczBridge.getCacheContextGunItem();
        }
    }

    private static int capacity(ServerPlayer player) {
        var api = new ModernKineticGunScriptAPI();
        api.setItemStack(player.getMainHandItem());
        api.setShooter(player);
        api.setDataHolder(IGunOperator.fromLivingEntity(player).getDataHolder());
        return api.getMaxAmmoCount();
    }

    // 下一发开火时 TaCZ 不还回当前偏移，曲线低于零的话连射会一路往下掉
    @GameTest(template = "empty", templateNamespace = Reference.MOD_ID, batch = "kl_tacz_pack")
    public static void recoilNeverPullsDown(GameTestHelper h) throws ReflectiveOperationException {
        if (!ModList.get().isLoaded("tacz")) {
            h.succeed();
            return;
        }
        for (KuvaGun model : KuvaGun.values()) {
            var weapon = KuvaArmory.reward(model.index, "fire", 23);
            var data = TimelessAPI.getCommonGunIndex(IGun.getIGunOrNull(weapon).getGunId(weapon)).orElseThrow().getGunData();
            // 样条类来自 TaCZ 内嵌的 commons-math，编译期没有
            Object pitch = data.getRecoil().getClass().getMethod("genPitchSplineFunction", float.class).invoke(data.getRecoil(), 1F);
            var at = pitch.getClass().getMethod("value", double.class);
            double[] knots = (double[]) pitch.getClass().getMethod("getKnots").invoke(pitch);
            double top = 0;
            for (double t = 0; t <= knots[knots.length - 1]; t++) {
                double value = (double) at.invoke(pitch, t);
                top = Math.max(top, value);
                h.assertTrue(value > -0.005, model + " 后坐力在 " + t + " 毫秒压到了 " + value);
            }
            h.assertTrue(top > 0.04, model + " 没有后坐力");
        }
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Reference.MOD_ID, batch = "kl_tacz_pack")
    public static void stockAccessoriesRoundTrip(GameTestHelper h) {
        if (!ModList.get().isLoaded("tacz")) {
            h.succeed();
            return;
        }
        int optics = 0, lights = 0, magazines = 0;
        for (KuvaGun model : KuvaGun.values()) {
            var weapon = KuvaArmory.reward(model.index, "fire", 23);
            var api = IGun.getIGunOrNull(weapon);
            h.assertTrue(api != null, "未加载 " + model);
            var info = TimelessAPI.getCommonGunIndex(api.getGunId(weapon)).orElseThrow().getGunData();
            boolean sidearm = model == KuvaGun.NUKOR || model == KuvaGun.BRAKK || model == KuvaGun.SEER
                    || model == KuvaGun.KRAKEN || model == KuvaGun.TWIN_STUBBAS;
            for (AttachmentType slot : new AttachmentType[]{AttachmentType.SCOPE, AttachmentType.LASER, AttachmentType.EXTENDED_MAG}) {
                boolean allowed = api.allowAttachmentType(weapon, slot);
                String id = switch (slot) {
                    case SCOPE -> sidearm ? "sight_sro_dot" : "sight_552";
                    case LASER -> sidearm ? "laser_compact" : "laser_peq15";
                    case EXTENDED_MAG -> sidearm ? "light_extended_mag_" : switch (model) {
                        case HEK, SOBEK, DRAKGOON, KOHM -> "shotgun_extended_mag_";
                        case CHAKKHURR -> "sniper_extended_mag_";
                        default -> "extended_mag_";
                    };
                    default -> throw new IllegalStateException();
                };
                int levels = slot == AttachmentType.EXTENDED_MAG ? 3 : 1;
                int previous = model.capacity;
                for (int grade = 1; grade <= levels; grade++) {
                    var key = KuvaIds.of("tacz", levels == 1 ? id : id + grade);
                    var part = AttachmentItemBuilder.create().setId(key).build();
                    h.assertTrue(api.allowAttachment(weapon, part) == allowed, "配件标签与槽位不匹配 " + model + " " + key);
                    api.installAttachment(h.getLevel().registryAccess(), weapon, part);
                    if (!allowed) {
                        h.assertTrue(api.getAttachment(h.getLevel().registryAccess(), weapon, slot).isEmpty(), "不兼容配件装入 " + model);
                        continue;
                    }
                    h.assertTrue(api.getAttachmentId(weapon, slot).equals(key), "原版配件未装入 " + model + " " + key);
                    if (levels == 3) {
                        int capacity = AttachmentDataUtils.getAmmoCountWithAttachment(weapon, info);
                        h.assertTrue(capacity > previous && api.getCurrentAmmoCount(weapon) == model.capacity,
                                "扩容档位未生效或凭空补充了弹药 " + model);
                        previous = capacity;
                    }
                    api.unloadAttachment(h.getLevel().registryAccess(), weapon, slot);
                    h.assertTrue(api.getAttachment(h.getLevel().registryAccess(), weapon, slot).isEmpty()
                            && AttachmentDataUtils.getAmmoCountWithAttachment(weapon, info) == model.capacity,
                            "拆卸后未恢复 " + model);
                }
                if (allowed && slot == AttachmentType.SCOPE) optics++;
                if (allowed && slot == AttachmentType.LASER) lights++;
                if (allowed && slot == AttachmentType.EXTENDED_MAG) magazines++;
            }
            h.assertTrue(KuvaGun.of(weapon) == model && KuvaWeaponUtil.getNumber(weapon) == 23
                    && "fire".equals(KuvaWeaponUtil.getType(weapon)), "改装后丢失赤毒属性 " + model);
        }
        h.assertTrue(optics == 14 && lights == 10 && magazines == 16, "原版兼容槽位缺失");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Reference.MOD_ID, batch = "kl_tacz_pack")
    public static void taczLoadedArsenal(GameTestHelper h) {
        if (ModList.get().isLoaded("tacz")) {
            h.assertTrue(KuvaArmory.gunsEnabled() && KuvaArmory.poolSize() == 33 && KuvaGun.values().length == 19,
                    "远程武装与主副弹药未备齐");
            for (int i = 0; i < KuvaArmory.size(); i++) {
                h.assertTrue(KuvaArmory.index(KuvaArmory.stack(i)) == i, "武器预览和档案下标不一致 " + i);
                if (!KuvaArmory.ranged(i)) continue;
                var gun = KuvaArmory.reward(i, "impact", 17);
                h.assertTrue(WeaponModuleHandler.hasBase(gun) && WeaponModuleHandler.hasBase(KuvaArmory.stack(i)),
                        "奖励和创造栏均应自带基础面板 " + i);
                if (i == KuvaArmory.ZARR) {
                    var panel = WeaponPanelData.collect(gun, java.util.Map.of("bursting_radius", .5D, "multishot", 1.18D),
                            StackCounts.NONE);
                    h.assertTrue(panel.stream().anyMatch(row -> row.spec().key().equals("bursting_radius")
                            && row.baseText().equals("+50%")), "赤毒枪械不应套用近战的固定爆炸半径");
                    h.assertTrue(panel.stream().anyMatch(row -> row.spec().key().equals("multishot")
                            && row.baseText().equals("x2.2")), "赤毒枪械的多重射击应按倍数显示在最终数值里");
                    h.assertTrue(panel.stream().noneMatch(row -> row.spec().always() && row.base() == 0),
                            "武器未配置的基础值不应显示为零");
                }
                h.assertTrue(KuvaArmory.index(gun) == i && KuvaWeaponUtil.getNumber(gun) == 17
                        && "impact".equals(KuvaWeaponUtil.getType(gun)), "远程奖励未保留武器、等级和元素");
                var api = com.tacz.guns.api.item.IGun.getIGunOrNull(gun);
                KuvaGun kind = KuvaGun.of(gun);
                h.assertTrue(api != null && kind == KuvaGun.byIndex(i)
                        && api.getCurrentAmmoCount(gun) == kind.capacity
                        && api.getGunId(gun).getPath().equals(kind.id), "TaCZ 未能读回奖励 " + i);
                var entry = TimelessAPI.getCommonGunIndex(api.getGunId(gun)).orElseThrow();
                var data = entry.getGunData();
                h.assertTrue(data.getAmmoAmount() == kind.capacity && data.getFireModeSet().contains(api.getFireMode(gun))
                        && api.getFireMode(gun).name().equals(kind.mode), "弹量或默认模式异常 " + kind);
                boolean secondary = switch (kind) {
                    case NUKOR, BRAKK, KRAKEN, SEER, TWIN_STUBBAS -> true;
                    default -> false;
                };
                h.assertTrue(data.getAmmoId().equals(secondary ? KuvaGunItems.SECONDARY_AMMO : KuvaGunItems.PRIMARY_AMMO),
                        "主副弹药错误 " + kind);
                var blast = entry.getBulletData().getExplosionData();
                h.assertTrue(kind.explosive(gun) == (blast != null && blast.isExplode() && blast.getRadius() > 0),
                        "爆炸属性不符 " + kind);
                var panel = WarframeTaczBridge.panel(gun, null);
                h.assertTrue(panel.critical() == kind.base.critical() && panel.criticalDamage() == kind.base.multiplier()
                        && panel.status() == kind.base.status(), "武器基础值不符 " + kind);
            }
        }
        h.succeed();
    }
}
