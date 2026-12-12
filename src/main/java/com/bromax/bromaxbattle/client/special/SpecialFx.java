package com.bromax.bromaxbattle.client.special;

import com.bromax.bromaxbattle.config.BromaxBattleConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.common.MinecraftForge;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** Client-only special attack effects: screen shake, particle trails on the weapon, visual-only block upheaval. */
public final class SpecialFx {
    private static final Random RANDOM = new Random();

    private static float shakeAmount;
    private static int shakeLeft, shakeTotal = 1;

    private record Trail(Player player, ParticleOptions particle, float height, float forward, float side, int count, int[] left) {}
    private static final List<Trail> TRAILS = new ArrayList<>();

    /** A copy of a real block drawn rising out of the ground and sinking back; the world is never changed. */
    private record Heave(BlockPos pos, BlockState state, long start, int life, float height, float tiltX, float tiltZ) {}
    private static final List<Heave> HEAVES = new ArrayList<>();

    /**
     * A see-through copy: {@code item} flies out from the user and back (boomerang), or {@code block}
     * drops from above onto a point ahead, tipping over (fall). Drawn only; nothing exists in the world.
     */
    private record Ghost(String mode, net.minecraft.world.item.ItemStack item, BlockState block, Vec3 origin, Vec3 fwd,
                         long start, int life, float distance, float height) {}
    private static final List<Ghost> GHOSTS = new ArrayList<>();

    /** {@code count} copies spread evenly over {@code spread} degrees (fan of thrown knives). */
    public static void ghost(Player player, String mode, String blockId, int ticks, float distance, float height, int count, float spread) {
        for (int i = 0; i < Math.max(1, count); i++) {
            float off = count <= 1 ? 0f : -spread / 2f + spread * i / (count - 1);
            ghostOne(player, mode, blockId, ticks, distance, height, off);
        }
    }

    private static void ghostOne(Player player, String mode, String blockId, int ticks, float distance, float height, float yawOffset) {
        float yaw = (player.getYRot() + yawOffset) * Mth.DEG_TO_RAD;
        Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        BlockState block = null;
        if (blockId != null) {
            var b = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(new net.minecraft.resources.ResourceLocation(blockId));
            block = b.defaultBlockState();
        }
        GHOSTS.add(new Ghost(mode, player.getMainHandItem().copy(), block, player.position(), fwd,
                player.level().getGameTime(), Math.max(1, ticks), distance, height));
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(SpecialFx::onTick);
        MinecraftForge.EVENT_BUS.addListener(SpecialFx::onCamera);
        MinecraftForge.EVENT_BUS.addListener(SpecialFx::onRender);
    }

    public static void shake(float amount, int ticks) {
        amount *= BromaxBattleConfig.screenShake();
        if (amount <= 0 || ticks <= 0) return;
        // a stronger or longer shake replaces a weaker one already running
        float now = shakeLeft > 0 ? shakeAmount * shakeLeft / shakeTotal : 0;
        if (amount >= now) {
            shakeAmount = amount;
            shakeLeft = shakeTotal = ticks;
        }
    }

    public static void trail(Player player, ParticleOptions particle, int ticks, float height, float forward, float side, int count) {
        TRAILS.add(new Trail(player, particle, height, forward, side, count, new int[]{ticks}));
    }

    /**
     * Blocks in a sector in front of {@code player} heave up, in a wave moving outward.
     * {@code arc} is the sector's full angle in degrees (360 = all around).
     */
    public static void upheaval(Player player, float forward, float radius, float arc, int ticks, float height) {
        Level level = player.level();
        int before = HEAVES.size();
        float yaw = player.getYRot() * Mth.DEG_TO_RAD;
        Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 origin = player.position();
        Vec3 centre = origin.add(fwd.scale(forward));
        int r = (int) Math.ceil(radius);
        long now = level.getGameTime();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double cx = centre.x + dx, cz = centre.z + dz;
                double dist = Math.hypot(dx, dz);
                if (dist > radius) continue;
                Vec3 rel = new Vec3(cx - origin.x, 0, cz - origin.z);
                if (rel.length() < 1.2) continue; // not under the player's feet
                if (arc < 360 && rel.normalize().dot(fwd) < Math.cos(Math.toRadians(arc / 2))) continue;
                int x = Mth.floor(cx), z = Mth.floor(cz);
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                if (Math.abs(y - player.getBlockY()) > 3) continue;
                BlockPos pos = new BlockPos(x, y, z);
                BlockState state = level.getBlockState(pos);
                if (state.isAir() || !state.getFluidState().isEmpty() || state.getRenderShape() != RenderShape.MODEL) continue;
                if (RANDOM.nextFloat() < 0.25f) continue;
                int delay = (int) (rel.length() * 1.5);
                float h = height * (0.5f + RANDOM.nextFloat() * 0.6f) * (float) (1.1 - 0.5 * dist / radius);
                HEAVES.add(new Heave(pos, state, now + delay, ticks, h, (RANDOM.nextFloat() - 0.5f) * 30f, (RANDOM.nextFloat() - 0.5f) * 30f));
            }
        }
        com.bromax.bromaxbattle.BromaxBattle.LOGGER.info("[BHB] upheaval: {} blocks at y {}", HEAVES.size() - before, player.getBlockY());
    }

    private static void onTick(net.minecraftforge.event.TickEvent.ClientTickEvent e) {
        if (e.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            TRAILS.clear();
            HEAVES.clear();
            GHOSTS.clear();
            shakeLeft = 0;
            return;
        }
        if (shakeLeft > 0) shakeLeft--;
        for (Iterator<Trail> it = TRAILS.iterator(); it.hasNext(); ) {
            Trail t = it.next();
            if (t.left()[0]-- <= 0 || t.player().isRemoved()) { it.remove(); continue; }
            Vec3 at = weaponPoint(t.player(), t.height(), t.forward(), t.side());
            for (int i = 0; i < t.count(); i++) {
                mc.level.addParticle(t.particle(), at.x + (RANDOM.nextDouble() - 0.5) * 0.25, at.y + (RANDOM.nextDouble() - 0.5) * 0.25,
                        at.z + (RANDOM.nextDouble() - 0.5) * 0.25, 0, 0.02, 0);
            }
        }
        long now = mc.level.getGameTime();
        for (Iterator<Heave> it = HEAVES.iterator(); it.hasNext(); ) {
            Heave h = it.next();
            if (now == h.start()) {
                for (int i = 0; i < 4; i++) mc.level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, h.state()),
                        h.pos().getX() + RANDOM.nextDouble(), h.pos().getY() + 1.05, h.pos().getZ() + RANDOM.nextDouble(), 0, 0.15, 0);
            }
            if (now > h.start() + h.life()) it.remove();
        }
        for (Iterator<Ghost> it = GHOSTS.iterator(); it.hasNext(); ) {
            Ghost g = it.next();
            long age = now - g.start();
            if (g.mode().equals("fall") && age == g.life() && g.block() != null) {
                Vec3 at = g.origin().add(g.fwd().scale(g.distance()));
                for (int i = 0; i < 24; i++) mc.level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, g.block()),
                        at.x + (RANDOM.nextDouble() - 0.5) * 2.5, at.y + 0.2, at.z + (RANDOM.nextDouble() - 0.5) * 2.5, 0, 0.2, 0);
            }
            if (!g.mode().equals("fall") && age % 2 == 0 && age <= g.life()) {
                Vec3 at = ghostPos(g, age);
                mc.level.addParticle(ParticleTypes.ENCHANTED_HIT, at.x, at.y, at.z, 0, 0, 0);
            }
            if (age > g.life() + 6) it.remove();
        }
    }

    /** Boomerang: out along the facing and back on a sine curve. Throw: straight out. Fall: straight down. */
    private static Vec3 ghostPos(Ghost g, float age) {
        float k = Mth.clamp(age / g.life(), 0f, 1f);
        if (g.mode().equals("throw")) return g.origin().add(g.fwd().scale(0.6 + k * g.distance())).add(0, g.height(), 0);
        if (g.mode().equals("fall")) {
            return g.origin().add(g.fwd().scale(g.distance())).add(0, g.height() * (1 - k * k), 0);
        }
        float out = Mth.sin(k * Mth.PI) * g.distance();
        Vec3 right = new Vec3(-g.fwd().z, 0, g.fwd().x);
        return g.origin().add(g.fwd().scale(out)).add(right.scale(Mth.sin(k * Mth.TWO_PI) * 0.8)).add(0, g.height(), 0);
    }

    /** Where a weapon held by {@code player} roughly is: above the feet, ahead and to the side. */
    public static Vec3 weaponPoint(Player player, float height, float forward, float side) {
        float yaw = player.getYRot() * Mth.DEG_TO_RAD;
        Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 right = new Vec3(-fwd.z, 0, fwd.x);
        return player.position().add(fwd.scale(forward)).add(right.scale(side)).add(0, height, 0);
    }

    private static void onCamera(ViewportEvent.ComputeCameraAngles e) {
        if (shakeLeft <= 0) return;
        float t = (float) (Minecraft.getInstance().level.getGameTime() + e.getPartialTick());
        float s = shakeAmount * Math.max(0f, (shakeLeft - (float) e.getPartialTick()) / shakeTotal);
        e.setYaw(e.getYaw() + Mth.sin(t * 2.7f) * s * 1.6f);
        e.setPitch(e.getPitch() + Mth.sin(t * 3.3f + 1f) * s * 1.6f);
        e.setRoll(e.getRoll() + Mth.sin(t * 2.1f + 2f) * s * 2.2f);
    }

    private static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || (HEAVES.isEmpty() && GHOSTS.isEmpty())) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float now = mc.level.getGameTime() + e.getPartialTick();
        Vec3 cam = e.getCamera().getPosition();
        PoseStack ps = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        for (Heave h : HEAVES) {
            float age = now - h.start();
            if (age < 0) continue;
            // up fast with a little overshoot, hold, sink over the last 8 ticks
            float y;
            if (age < 4) y = h.height() * Mth.sin(age / 4f * Mth.HALF_PI) * 1.1f;
            else if (age > h.life() - 8) y = h.height() * Math.max(0f, (h.life() - age) / 8f);
            else y = h.height();
            float tilt = Math.min(1f, age / 4f);
            ps.pushPose();
            ps.translate(h.pos().getX() - cam.x + 0.5, h.pos().getY() - cam.y + y, h.pos().getZ() - cam.z + 0.5);
            ps.mulPose(Axis.XP.rotationDegrees(h.tiltX() * tilt));
            ps.mulPose(Axis.ZP.rotationDegrees(h.tiltZ() * tilt));
            ps.translate(-0.5, 0, -0.5);
            int light = LevelRenderer.getLightColor(mc.level, h.pos().above());
            mc.getBlockRenderer().renderSingleBlock(h.state(), ps, buffers, light, OverlayTexture.NO_OVERLAY);
            ps.popPose();
        }
        for (Ghost g : GHOSTS) {
            float age = now - g.start();
            if (age < 0 || age > g.life() + (g.mode().equals("fall") ? 6 : 0)) continue;
            if (g.mode().equals("throw") && age > g.life()) continue;
            Vec3 at = ghostPos(g, age);
            float yawDeg = (float) Math.toDegrees(Math.atan2(-g.fwd().x, g.fwd().z));
            ps.pushPose();
            ps.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
            int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(at));
            if (g.mode().equals("fall") && g.block() != null) {
                // a felled trunk: tips forward as it drops, lies flat on landing
                ps.mulPose(Axis.YP.rotationDegrees(-yawDeg));
                ps.mulPose(Axis.XP.rotationDegrees(90f * Math.min(1f, age / g.life())));
                ps.scale(1f, 3f, 1f);
                ps.translate(-0.5, 0, -0.5);
                mc.getBlockRenderer().renderSingleBlock(g.block(), ps, buffers, light, OverlayTexture.NO_OVERLAY);
            } else {
                ps.mulPose(Axis.YP.rotationDegrees(-yawDeg));
                ps.mulPose(Axis.XP.rotationDegrees(90f));
                if (g.mode().equals("throw")) ps.mulPose(Axis.ZP.rotationDegrees(-45f)); // blade first
                else ps.mulPose(Axis.ZP.rotationDegrees(age * 45f)); // spins flat like a thrown hatchet
                ps.scale(1.2f, 1.2f, 1.2f);
                mc.getItemRenderer().renderStatic(g.item(), net.minecraft.world.item.ItemDisplayContext.FIXED, light,
                        OverlayTexture.NO_OVERLAY, ps, buffers, mc.level, 0);
            }
            ps.popPose();
        }
        buffers.endBatch();
    }

    private SpecialFx() {}
}
