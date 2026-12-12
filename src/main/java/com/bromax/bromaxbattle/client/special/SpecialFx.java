package com.bromax.bromaxbattle.client.special;

import com.bromax.bromaxbattle.config.BromaxBattleConfig;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** Client-only special attack effects: screen shake, particle trails on the weapon, visual-only block upheaval. */
@SideOnly(Side.CLIENT)
public final class SpecialFx {
    private static final Random RANDOM = new Random();
    private static final float DEG = (float) Math.PI / 180f;

    private static float shakeAmount;
    private static int shakeLeft, shakeTotal = 1;

    private static final class Trail {
        final EntityPlayer player; final EnumParticleTypes particle; final float height, forward, side; final int count; int left;
        Trail(EntityPlayer player, EnumParticleTypes particle, float height, float forward, float side, int count, int left) {
            this.player = player; this.particle = particle; this.height = height; this.forward = forward; this.side = side;
            this.count = count; this.left = left;
        }
    }
    private static final List<Trail> TRAILS = new ArrayList<>();

    /** A copy of a real block drawn rising out of the ground and sinking back; the world is never changed. */
    private static final class Heave {
        final BlockPos pos; final IBlockState state; final long start; final int life; final float height, tiltX, tiltZ;
        Heave(BlockPos pos, IBlockState state, long start, int life, float height, float tiltX, float tiltZ) {
            this.pos = pos; this.state = state; this.start = start; this.life = life; this.height = height; this.tiltX = tiltX; this.tiltZ = tiltZ;
        }
    }
    private static final List<Heave> HEAVES = new ArrayList<>();

    /**
     * A see-through copy: {@code item} flies out from the user and back (boomerang), or {@code block}
     * drops from above onto a point ahead, tipping over (fall). Drawn only; nothing exists in the world.
     */
    private static final class Ghost {
        final String mode; final ItemStack item; final IBlockState block; final Vec3d origin, fwd;
        final long start; final int life; final float distance, height;
        Ghost(String mode, ItemStack item, IBlockState block, Vec3d origin, Vec3d fwd, long start, int life, float distance, float height) {
            this.mode = mode; this.item = item; this.block = block; this.origin = origin; this.fwd = fwd;
            this.start = start; this.life = life; this.distance = distance; this.height = height;
        }
    }
    private static final List<Ghost> GHOSTS = new ArrayList<>();

    /** {@code count} copies spread evenly over {@code spread} degrees (fan of thrown knives). */
    public static void ghost(EntityPlayer player, String mode, String blockId, int ticks, float distance, float height, int count, float spread) {
        for (int i = 0; i < Math.max(1, count); i++) {
            float off = count <= 1 ? 0f : -spread / 2f + spread * i / (count - 1);
            ghostOne(player, mode, blockId, ticks, distance, height, off);
        }
    }

    private static void ghostOne(EntityPlayer player, String mode, String blockId, int ticks, float distance, float height, float yawOffset) {
        float yaw = (player.rotationYaw + yawOffset) * DEG;
        Vec3d fwd = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
        IBlockState block = null;
        if (blockId != null) {
            Block b = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(blockId));
            if (b != null) block = b.getDefaultState();
        }
        GHOSTS.add(new Ghost(mode, player.getHeldItemMainhand().copy(), block, player.getPositionVector(), fwd,
                player.world.getTotalWorldTime(), Math.max(1, ticks), distance, height));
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

    public static void trail(EntityPlayer player, EnumParticleTypes particle, int ticks, float height, float forward, float side, int count) {
        TRAILS.add(new Trail(player, particle, height, forward, side, count, ticks));
    }

    /**
     * Blocks in a sector in front of {@code player} heave up, in a wave moving outward.
     * {@code arc} is the sector's full angle in degrees (360 = all around).
     */
    public static void upheaval(EntityPlayer player, float forward, float radius, float arc, int ticks, float height) {
        World level = player.world;
        float yaw = player.rotationYaw * DEG;
        Vec3d fwd = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3d origin = player.getPositionVector();
        Vec3d centre = origin.add(fwd.scale(forward));
        int r = (int) Math.ceil(radius);
        long now = level.getTotalWorldTime();
        int feetY = MathHelper.floor(player.posY);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double cx = centre.x + dx, cz = centre.z + dz;
                double dist = Math.hypot(dx, dz);
                if (dist > radius) continue;
                Vec3d rel = new Vec3d(cx - origin.x, 0, cz - origin.z);
                if (rel.lengthVector() < 1.2) continue; // not under the player's feet
                if (arc < 360 && rel.normalize().dotProduct(fwd) < Math.cos(Math.toRadians(arc / 2))) continue;
                int x = MathHelper.floor(cx), z = MathHelper.floor(cz);
                BlockPos pos = level.getTopSolidOrLiquidBlock(new BlockPos(x, 0, z)).down();
                if (Math.abs(pos.getY() - (feetY - 1)) > 3) continue;
                IBlockState state = level.getBlockState(pos);
                if (state.getMaterial() == Material.AIR || state.getMaterial().isLiquid()
                        || state.getRenderType() != EnumBlockRenderType.MODEL) continue;
                if (RANDOM.nextFloat() < 0.25f) continue;
                int delay = (int) (rel.lengthVector() * 1.5);
                float h = height * (0.5f + RANDOM.nextFloat() * 0.6f) * (float) (1.1 - 0.5 * dist / radius);
                HEAVES.add(new Heave(pos, state, now + delay, ticks, h, (RANDOM.nextFloat() - 0.5f) * 30f, (RANDOM.nextFloat() - 0.5f) * 30f));
            }
        }
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null) {
            TRAILS.clear();
            HEAVES.clear();
            GHOSTS.clear();
            shakeLeft = 0;
            return;
        }
        if (mc.isGamePaused()) return;
        if (shakeLeft > 0) shakeLeft--;
        for (Iterator<Trail> it = TRAILS.iterator(); it.hasNext(); ) {
            Trail t = it.next();
            if (t.left-- <= 0 || t.player.isDead) { it.remove(); continue; }
            Vec3d at = weaponPoint(t.player, t.height, t.forward, t.side);
            for (int i = 0; i < t.count; i++) {
                mc.world.spawnParticle(t.particle, at.x + (RANDOM.nextDouble() - 0.5) * 0.25, at.y + (RANDOM.nextDouble() - 0.5) * 0.25,
                        at.z + (RANDOM.nextDouble() - 0.5) * 0.25, 0, 0.02, 0);
            }
        }
        long now = mc.world.getTotalWorldTime();
        for (Iterator<Heave> it = HEAVES.iterator(); it.hasNext(); ) {
            Heave h = it.next();
            if (now == h.start) {
                for (int i = 0; i < 4; i++) mc.world.spawnParticle(EnumParticleTypes.BLOCK_CRACK,
                        h.pos.getX() + RANDOM.nextDouble(), h.pos.getY() + 1.05, h.pos.getZ() + RANDOM.nextDouble(), 0, 0.15, 0,
                        Block.getStateId(h.state));
            }
            if (now > h.start + h.life) it.remove();
        }
        for (Iterator<Ghost> it = GHOSTS.iterator(); it.hasNext(); ) {
            Ghost g = it.next();
            long age = now - g.start;
            if (g.mode.equals("fall") && age == g.life && g.block != null) {
                Vec3d at = g.origin.add(g.fwd.scale(g.distance));
                for (int i = 0; i < 24; i++) mc.world.spawnParticle(EnumParticleTypes.BLOCK_CRACK,
                        at.x + (RANDOM.nextDouble() - 0.5) * 2.5, at.y + 0.2, at.z + (RANDOM.nextDouble() - 0.5) * 2.5, 0, 0.2, 0,
                        Block.getStateId(g.block));
            }
            if (!g.mode.equals("fall") && age % 2 == 0 && age <= g.life) {
                Vec3d at = ghostPos(g, age);
                mc.world.spawnParticle(EnumParticleTypes.CRIT_MAGIC, at.x, at.y, at.z, 0, 0, 0);
            }
            if (age > g.life + 6) it.remove();
        }
    }

    /** Boomerang: out along the facing and back on a sine curve. Throw: straight out. Fall: straight down. */
    private static Vec3d ghostPos(Ghost g, float age) {
        float k = MathHelper.clamp(age / g.life, 0f, 1f);
        if (g.mode.equals("throw")) return g.origin.add(g.fwd.scale(0.6 + k * g.distance)).addVector(0, g.height, 0);
        if (g.mode.equals("fall")) return g.origin.add(g.fwd.scale(g.distance)).addVector(0, g.height * (1 - k * k), 0);
        float out = MathHelper.sin(k * (float) Math.PI) * g.distance;
        Vec3d right = new Vec3d(-g.fwd.z, 0, g.fwd.x);
        return g.origin.add(g.fwd.scale(out)).add(right.scale(MathHelper.sin(k * (float) Math.PI * 2) * 0.8)).addVector(0, g.height, 0);
    }

    /** Where a weapon held by {@code player} roughly is: above the feet, ahead and to the side. */
    public static Vec3d weaponPoint(EntityPlayer player, float height, float forward, float side) {
        float yaw = player.rotationYaw * DEG;
        Vec3d fwd = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3d right = new Vec3d(-fwd.z, 0, fwd.x);
        return player.getPositionVector().add(fwd.scale(forward)).add(right.scale(side)).addVector(0, height, 0);
    }

    @SubscribeEvent
    public void onCamera(EntityViewRenderEvent.CameraSetup e) {
        if (shakeLeft <= 0 || Minecraft.getMinecraft().world == null) return;
        float pt = (float) e.getRenderPartialTicks();
        float t = Minecraft.getMinecraft().world.getTotalWorldTime() + pt;
        float s = shakeAmount * Math.max(0f, (shakeLeft - pt) / shakeTotal);
        e.setYaw(e.getYaw() + MathHelper.sin(t * 2.7f) * s * 1.6f);
        e.setPitch(e.getPitch() + MathHelper.sin(t * 3.3f + 1f) * s * 1.6f);
        e.setRoll(e.getRoll() + MathHelper.sin(t * 2.1f + 2f) * s * 2.2f);
    }

    private static void light(Minecraft mc, BlockPos pos) {
        int light = mc.world.getCombinedLight(pos, 0);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light % 65536, light / 65536f);
    }

    @SubscribeEvent
    public void onRender(RenderWorldLastEvent e) {
        if (HEAVES.isEmpty() && GHOSTS.isEmpty()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null) return;
        float now = mc.world.getTotalWorldTime() + e.getPartialTicks();
        double camX = TileEntityRendererDispatcher.staticPlayerX, camY = TileEntityRendererDispatcher.staticPlayerY,
                camZ = TileEntityRendererDispatcher.staticPlayerZ;
        mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        GlStateManager.enableRescaleNormal();
        for (Heave h : HEAVES) {
            float age = now - h.start;
            if (age < 0) continue;
            // up fast with a little overshoot, hold, sink over the last 8 ticks
            float y;
            if (age < 4) y = h.height * MathHelper.sin(age / 4f * (float) Math.PI / 2) * 1.1f;
            else if (age > h.life - 8) y = h.height * Math.max(0f, (h.life - age) / 8f);
            else y = h.height;
            float tilt = Math.min(1f, age / 4f);
            GlStateManager.pushMatrix();
            GlStateManager.translate(h.pos.getX() - camX + 0.5, h.pos.getY() - camY + y, h.pos.getZ() - camZ + 0.5);
            GlStateManager.rotate(h.tiltX * tilt, 1, 0, 0);
            GlStateManager.rotate(h.tiltZ * tilt, 0, 0, 1);
            GlStateManager.translate(-0.5, 0, 0.5);
            light(mc, h.pos.up());
            mc.getBlockRendererDispatcher().renderBlockBrightness(h.state, 1f);
            GlStateManager.popMatrix();
        }
        for (Ghost g : GHOSTS) {
            float age = now - g.start;
            if (age < 0 || age > g.life + (g.mode.equals("fall") ? 6 : 0)) continue;
            if (g.mode.equals("throw") && age > g.life) continue;
            Vec3d at = ghostPos(g, age);
            float yawDeg = (float) Math.toDegrees(Math.atan2(-g.fwd.x, g.fwd.z));
            GlStateManager.pushMatrix();
            GlStateManager.translate(at.x - camX, at.y - camY, at.z - camZ);
            light(mc, new BlockPos(at));
            if (g.mode.equals("fall") && g.block != null) {
                // a felled trunk: tips forward as it drops, lies flat on landing
                GlStateManager.rotate(-yawDeg, 0, 1, 0);
                GlStateManager.rotate(90f * Math.min(1f, age / g.life), 1, 0, 0);
                GlStateManager.scale(1f, 3f, 1f);
                GlStateManager.translate(-0.5, 0, 0.5);
                mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
                mc.getBlockRendererDispatcher().renderBlockBrightness(g.block, 1f);
            } else {
                GlStateManager.rotate(-yawDeg, 0, 1, 0);
                GlStateManager.rotate(90f, 1, 0, 0);
                if (g.mode.equals("throw")) GlStateManager.rotate(-45f, 0, 0, 1); // blade first
                else GlStateManager.rotate(age * 45f, 0, 0, 1); // spins flat like a thrown hatchet
                GlStateManager.scale(1.2f, 1.2f, 1.2f);
                mc.getRenderItem().renderItem(g.item, ItemCameraTransforms.TransformType.FIXED);
            }
            GlStateManager.popMatrix();
        }
        GlStateManager.disableRescaleNormal();
    }

    private SpecialFx() {}

    public static final SpecialFx INSTANCE = new SpecialFx();
}
