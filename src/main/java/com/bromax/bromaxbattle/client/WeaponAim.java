package com.bromax.bromaxbattle.client;

import com.bromax.bromaxbattle.BromaxBattle;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.EnumHandSide;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import javax.vecmath.AxisAngle4f;
import javax.vecmath.Matrix3f;
import javax.vecmath.Quat4f;
import javax.vecmath.Vector3f;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Around the strike, turns the weapon so it hits what is in front: blade forward with an edge
 * leading the swing (point first for thrusts). Data from aim.json (tools/bake_aim.py on the
 * 1.21.1 branch). Port of the 1.21.1 WeaponAim, run through BROMAX's Lib's HeldItemHooks.
 */
@SideOnly(Side.CLIENT)
public final class WeaponAim {
    private static final class Aim {
        final float hit, end, stop; final Vector3f swing; final boolean thrust;
        Aim(float hit, float end, float stop, Vector3f swing, boolean thrust) {
            this.hit = hit; this.end = end; this.stop = stop; this.swing = swing; this.thrust = thrust;
        }
    }

    /** The blade, flat and cutting side of a handheld item, in the frame just before it is rendered. */
    private static final Vector3f BLADE = normalized(new Vector3f(0f, 0.985f, -0.17f));
    private static final Vector3f FLAT = new Vector3f(1f, 0f, 0f);

    private static final FloatBuffer BUFFER = BufferUtils.createFloatBuffer(16);
    private static final float[] ITEM = new float[16];
    private static Map<String, Aim> aims;

    private WeaponAim() {}

    private static Vector3f normalized(Vector3f v) {
        v.normalize();
        return v;
    }

    private static Map<String, Aim> aims() {
        if (aims != null) return aims;
        aims = new HashMap<>();
        try (InputStream in = WeaponAim.class.getClassLoader().getResourceAsStream("assets/bromax_battle/aim.json")) {
            JsonObject root = new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            for (Map.Entry<String, JsonElement> e : root.entrySet()) {
                JsonObject o = e.getValue().getAsJsonObject();
                JsonArray s = o.getAsJsonArray("swing");
                aims.put(e.getKey(), new Aim(o.get("hit").getAsFloat(), o.get("end").getAsFloat(), o.get("stop").getAsFloat(),
                        new Vector3f(s.get(0).getAsFloat(), s.get(1).getAsFloat(), s.get(2).getAsFloat()),
                        o.get("thrust").getAsBoolean()));
            }
        } catch (Exception e) {
            BromaxBattle.LOGGER.error("[BHB] Could not read aim.json", e);
        }
        return aims;
    }

    private static float smooth(float t) {
        t = Math.max(0f, Math.min(1f, t));
        return t * t * (3f - 2f * t);
    }

    /** Upper-left 3x3 of a column-major OpenGL matrix. */
    private static Matrix3f rotationPart(float[] m) {
        return new Matrix3f(m[0], m[4], m[8], m[1], m[5], m[9], m[2], m[6], m[10]);
    }

    private static Matrix3f columns(Vector3f x, Vector3f y, Vector3f z) {
        Matrix3f r = new Matrix3f();
        r.setColumn(0, x);
        r.setColumn(1, y);
        r.setColumn(2, z);
        return r;
    }

    /** The item's rotation within the player model. Divided out first: view matrices may be mirrored. */
    private static Matrix3f relative(float[] model, float[] item) {
        Matrix3f r = rotationPart(model);
        r.invert();
        r.mul(rotationPart(item));
        Vector3f x = new Vector3f(), y = new Vector3f(), z = new Vector3f();
        r.getColumn(0, x); r.getColumn(1, y); r.getColumn(2, z);
        return columns(normalized(x), normalized(y), normalized(z));
    }

    private static Matrix3f basis(Vector3f blade, Vector3f flat) {
        Vector3f third = new Vector3f();
        third.cross(blade, flat);
        return columns(blade, flat, third);
    }

    private static Vector3f transform(Matrix3f m, Vector3f v) {
        Vector3f out = new Vector3f(v);
        m.transform(out);
        return out;
    }

    /** Hook for HeldItemHooks: multiplies the aim correction onto the item's matrix. */
    public static void apply(EntityLivingBase entity, EnumHandSide side, float[] layerStart) {
        if (!(entity instanceof AbstractClientPlayer)) return;
        AbstractClientPlayer player = (AbstractClientPlayer) entity;
        boolean offhand = side != player.getPrimaryHand();
        PlayerAnim.Swing swing = PlayerAnim.swing(player, offhand);
        if (swing == null) return;
        Aim aim = aims().get(swing.id.toString());
        if (aim == null) return;

        float t = PlayerAnim.tick(swing, Minecraft.getMinecraft().getRenderPartialTicks());
        float start = aim.hit * 0.35f;
        float w = t <= aim.hit ? smooth((t - start) / Math.max(1f, aim.hit - 1f - start))
                : 1f - smooth((t - aim.hit - 2f) / Math.max(1f, aim.stop - aim.hit - 3f));
        if (w <= 0.001f) return;

        BUFFER.clear();
        GlStateManager.getFloat(GL11.GL_MODELVIEW_MATRIX, BUFFER);
        BUFFER.get(ITEM);
        Matrix3f current = relative(layerStart, ITEM);

        Vector3f blade = normalized(new Vector3f(0f, 0.12f, -1f));
        Vector3f flat;
        if (aim.thrust) {
            flat = transform(current, FLAT);                          // keep the roll, only aim the point
        } else {
            Vector3f swingDir = new Vector3f(aim.swing);
            if (offhand) swingDir.x = -swingDir.x;                    // the off hand plays it mirrored
            flat = new Vector3f();
            flat.cross(blade, swingDir);                              // flat square to the swing = edge leads
            if (flat.lengthSquared() < 0.05f) flat = new Vector3f(1f, 0f, 0f);
            if (flat.dot(transform(current, FLAT)) < 0f) flat.negate();
        }
        Vector3f along = new Vector3f(blade);
        along.scale(flat.dot(blade));
        flat.sub(along);
        flat.normalize();
        Vector3f sourceFlat = new Vector3f(FLAT);
        Vector3f sourceAlong = new Vector3f(BLADE);
        sourceAlong.scale(FLAT.dot(BLADE));
        sourceFlat.sub(sourceAlong);
        sourceFlat.normalize();

        Matrix3f target = basis(blade, flat);
        Matrix3f source = basis(new Vector3f(BLADE), sourceFlat);
        source.transpose();
        target.mul(source);
        // full = current^-1 * target, then eased in by w
        Matrix3f full = new Matrix3f(current);
        full.transpose();
        full.mul(target);

        Quat4f q = new Quat4f();
        q.set(full);
        Quat4f eased = new Quat4f(0f, 0f, 0f, 1f);
        eased.interpolate(q, w);
        AxisAngle4f aa = new AxisAngle4f();
        aa.set(eased);
        if (Math.abs(aa.angle) < 1e-4f) return;
        GlStateManager.rotate((float) Math.toDegrees(aa.angle), aa.x, aa.y, aa.z);
    }
}
