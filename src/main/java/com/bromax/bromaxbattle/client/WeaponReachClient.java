package com.bromax.bromaxbattle.client;

import com.bromax.bromaxbattle.combat.AoeCalculator;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import com.bromax.bromaxlib.client.AttackHooks;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.util.EntitySelectors;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.List;

/**
 * Long weapons hit from further away. 1.12.2 has no entity reach attribute, so after the game picks
 * what the crosshair points at, this looks again out to the weapon's reach and takes an entity the
 * normal 3-block pick missed. The server accepts melee hits up to 6 blocks away.
 */
@SideOnly(Side.CLIENT)
public final class WeaponReachClient {
    private static final double BASE = 3.0;

    public static void register() {
        AttackHooks.AFTER_PICK.add(WeaponReachClient::extend);
    }

    private static void extend(Minecraft mc, float partialTicks) {
        Entity view = mc.getRenderViewEntity();
        if (view == null || mc.world == null || mc.player == null || mc.playerController == null) return;
        if (mc.playerController.extendedReach()) return;   // creative already reaches 6
        RayTraceResult cur = mc.objectMouseOver;
        if (cur != null && cur.typeOfHit == RayTraceResult.Type.ENTITY) return;
        WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(mc.player.getHeldItemMainhand());
        if (attrs == null) return;
        float extra = AoeCalculator.extraReach(attrs.category);
        if (extra <= 0f) return;

        double reach = BASE + extra;
        Vec3d eye = view.getPositionEyes(partialTicks);
        Vec3d look = view.getLook(partialTicks);
        Vec3d end = eye.addVector(look.x * reach, look.y * reach, look.z * reach);
        double limit = reach;
        if (cur != null && cur.typeOfHit == RayTraceResult.Type.BLOCK) limit = Math.min(limit, cur.hitVec.distanceTo(eye));

        List<Entity> list = mc.world.getEntitiesInAABBexcluding(view,
                view.getEntityBoundingBox().expand(look.x * reach, look.y * reach, look.z * reach).grow(1.0),
                e -> EntitySelectors.NOT_SPECTATING.apply(e) && e != null && e.canBeCollidedWith());
        Entity best = null;
        Vec3d bestHit = null;
        double bestDist = limit;
        for (Entity e : list) {
            AxisAlignedBB box = e.getEntityBoundingBox().grow(e.getCollisionBorderSize());
            RayTraceResult hit = box.calculateIntercept(eye, end);
            if (hit == null) continue;
            double d = eye.distanceTo(hit.hitVec);
            if (d <= BASE || d >= bestDist) continue;   // vanilla's own pick covers the first 3 blocks
            if (e.getLowestRidingEntity() == view.getLowestRidingEntity() && !e.canRiderInteract()) continue;
            best = e;
            bestHit = hit.hitVec;
            bestDist = d;
        }
        if (best == null) return;
        mc.objectMouseOver = new RayTraceResult(best, bestHit);
        mc.pointedEntity = best;
    }

    private WeaponReachClient() {}
}
