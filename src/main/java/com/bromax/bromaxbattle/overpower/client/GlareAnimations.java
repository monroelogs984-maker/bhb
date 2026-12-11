package com.bromax.bromaxbattle.overpower.client;

import com.bromax.bromaxbattle.BromaxBattle;
import com.bromax.bromaxlib.animation.AnimationController;
import com.bromax.bromaxlib.animation.AnimationDefinition;
import com.bromax.bromaxlib.animation.AnimationRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Plays the Glare Strike pose and, after the pose, the thrust, through BROMAX's Lib's animation engine. */
@SideOnly(Side.CLIENT)
public class GlareAnimations {
    private static final ResourceLocation POSE = new ResourceLocation(BromaxBattle.MOD_ID, "glare_pose");
    private static final ResourceLocation THRUST = new ResourceLocation(BromaxBattle.MOD_ID, "glare_thrust");
    private static final List<long[]> PENDING = new ArrayList<>(); // {entityId, playAtTick}

    public static void play(int entityId, int poseTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null) return;
        Entity e = mc.world.getEntityByID(entityId);
        if (e == null) return;
        AnimationDefinition pose = AnimationRegistry.INSTANCE.get(POSE);
        if (pose != null) AnimationController.INSTANCE.play(e.getUniqueID(), pose, 1f);
        PENDING.add(new long[]{entityId, mc.world.getTotalWorldTime() + poseTicks});
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null) { PENDING.clear(); return; }
        long now = mc.world.getTotalWorldTime();
        for (Iterator<long[]> it = PENDING.iterator(); it.hasNext(); ) {
            long[] p = it.next();
            if (now < p[1]) continue;
            it.remove();
            Entity e = mc.world.getEntityByID((int) p[0]);
            AnimationDefinition thrust = AnimationRegistry.INSTANCE.get(THRUST);
            if (e != null && thrust != null) AnimationController.INSTANCE.play(e.getUniqueID(), thrust, 1f);
        }
    }
}
