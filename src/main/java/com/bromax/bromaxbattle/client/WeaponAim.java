package com.bromax.bromaxbattle.client;

import com.bromax.bromaxbattle.BromaxBattle;
import com.bromax.bromaxbattle.animation.AnimationController;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Around the strike, turns the weapon so it hits what is in front: blade forward with an edge
 * leading the swing (point first for thrusts). Data comes from tools/bake_aim.py.
 */
public final class WeaponAim {
    private record Aim(float hit, float end, float stop, Vector3f swing, boolean thrust) {}

    private static Map<String, Aim> aims;

    /** The blade, flat and cutting side of a handheld item, in the frame just before it is rendered. */
    private static final Vector3f BLADE = new Vector3f(0f, 0.985f, -0.17f).normalize();
    private static final Vector3f FLAT = new Vector3f(1f, 0f, 0f);

    private WeaponAim() {}

    private static Map<String, Aim> aims() {
        if (aims != null) return aims;
        aims = new HashMap<>();
        try (var in = WeaponAim.class.getClassLoader().getResourceAsStream("assets/bromax_battle/aim.json")) {
            for (var e : JsonParser.parseReader(new InputStreamReader(in)).getAsJsonObject().entrySet()) {
                JsonObject o = e.getValue().getAsJsonObject();
                var s = o.getAsJsonArray("swing");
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

    /** The item's rotation within the player model. Divided out first: view matrices may be mirrored. */
    private static Quaternionf relative(Matrix4f model, Matrix4f item) {
        Matrix3f r = new Matrix3f(model).invert().mul(new Matrix3f(item));
        Vector3f x = r.getColumn(0, new Vector3f()).normalize();
        Vector3f y = r.getColumn(1, new Vector3f()).normalize();
        Vector3f z = r.getColumn(2, new Vector3f()).normalize();
        return new Quaternionf().setFromNormalized(new Matrix3f(x, y, z));
    }

    private static Matrix3f basis(Vector3f blade, Vector3f flat) {
        return new Matrix3f(blade, flat, new Vector3f(blade).cross(flat));
    }

    /**
     * Extra rotation for the item, or null.
     *
     * @param model pose at the start of the held-item layer (player model space: -Z forward, +Y down)
     * @param item  pose right before the item is drawn
     */
    public static Quaternionf correction(UUID id, boolean offhand, Matrix4f model, Matrix4f item) {
        var anim = AnimationController.INSTANCE.currentAnimation(id, offhand);
        Aim aim = anim == null ? null : aims().get(anim.toString());
        if (aim == null) return null;
        float t = offhand ? AnimationController.INSTANCE.interpolatedOffhandTick(id)
                : AnimationController.INSTANCE.interpolatedTick(id);
        float start = aim.hit * 0.35f;
        float w = t <= aim.hit ? smooth((t - start) / Math.max(1f, aim.hit - 1f - start))
                : 1f - smooth((t - aim.hit - 2f) / Math.max(1f, aim.stop - aim.hit - 3f));
        if (w <= 0.001f) return null;

        Quaternionf current = relative(model, item);
        Vector3f blade = new Vector3f(0f, 0.12f, -1f).normalize();
        Vector3f flat;
        if (aim.thrust) {
            flat = current.transform(new Vector3f(FLAT));            // keep the roll, only aim the point
        } else {
            Vector3f swing = new Vector3f(aim.swing);
            if (offhand) swing.x = -swing.x;                          // the off hand plays it mirrored
            flat = new Vector3f(blade).cross(swing);                  // flat square to the swing = edge leads
            if (flat.lengthSquared() < 0.05f) flat = new Vector3f(1f, 0f, 0f);
            if (flat.dot(current.transform(new Vector3f(FLAT))) < 0f) flat.negate();
        }
        flat.sub(new Vector3f(blade).mul(flat.dot(blade))).normalize();
        Vector3f sourceFlat = new Vector3f(FLAT).sub(new Vector3f(BLADE).mul(FLAT.dot(BLADE))).normalize();
        Matrix3f target = basis(blade, flat).mul(basis(BLADE, sourceFlat).transpose());
        Quaternionf full = new Quaternionf(current).conjugate().mul(new Quaternionf().setFromNormalized(target));
        return new Quaternionf().slerp(full, w);
    }
}
