package com.bromax.bromaxbattle.client;

import com.bromax.bromaxbattle.combat.CombatSounds;
import com.bromax.bromaxbattle.mobs.MobAttacks;
import com.bromax.bromaxbattle.overpower.network.OpNetwork;
import com.bromax.bromaxbattle.weapon.AttackDefinition;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.bromax.bromaxlib.playeranim.api.layered.IAnimation;
import com.bromax.bromaxlib.playeranim.api.layered.KeyframeAnimationPlayer;
import com.bromax.bromaxlib.playeranim.api.layered.ModifierLayer;
import com.bromax.bromaxlib.playeranim.api.layered.modifier.MirrorModifier;
import com.bromax.bromaxlib.playeranim.api.layered.modifier.SpeedModifier;
import com.bromax.bromaxlib.playeranim.core.data.KeyframeAnimation;
import com.bromax.bromaxlib.playeranim.impl.animation.AnimationApplier;
import com.bromax.bromaxlib.playeranim.minecraftApi.EntityAnimationHooks;
import com.bromax.bromaxlib.playeranim.minecraftApi.PlayerAnimationRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.SoundCategory;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/** Plays mob weapon moves (features.mobAttacks) through BROMAX's Lib's mob animation hook. */
@SideOnly(Side.CLIENT)
public final class MobAnim {
    private static final class Running {
        final AnimationApplier applier;
        CombatSounds.Cue cue;
        int soundIn;
        Running(AnimationApplier applier) { this.applier = applier; }
    }

    private static final Map<Integer, Running> RUNNING = new HashMap<>();

    public static void register() {
        EntityAnimationHooks.addProvider(MobAnim::active);
    }

    public static void receive(OpNetwork.MobSwing p) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null) return;
        Entity ent = mc.world.getEntityByID(p.entityId);
        if (!(ent instanceof EntityLiving)) return;
        EntityLiving mob = (EntityLiving) ent;
        WeaponAttributes attrs = MobAttacks.movesFor(mob.getHeldItemMainhand());
        if (attrs == null) return;
        AttackDefinition attack = attrs.attacks.get(Math.max(0, Math.min(p.variant, attrs.attacks.size() - 1)));
        if (attack.animation == null || !(PlayerAnimationRegistry.getAnimation(attack.animation) instanceof KeyframeAnimation)) return;
        KeyframeAnimation data = (KeyframeAnimation) PlayerAnimationRegistry.getAnimation(attack.animation);
        ModifierLayer<IAnimation> layer = new ModifierLayer<>(new KeyframeAnimationPlayer(data));
        layer.addModifierLast(new SpeedModifier(data.stopTick / (float) Math.max(1, p.ticks)));
        if (mob.getPrimaryHand() == EnumHandSide.LEFT) layer.addModifierLast(new MirrorModifier());
        Running r = new Running(new AnimationApplier(layer));
        r.cue = CombatSounds.swing(attrs.category, attack, mob.getRNG());
        r.soundIn = Math.max(0, p.hit - 2);
        RUNNING.put(mob.getEntityId(), r);
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (RUNNING.isEmpty() || mc.isGamePaused()) return;
        if (mc.world == null) { RUNNING.clear(); return; }
        for (Iterator<Map.Entry<Integer, Running>> it = RUNNING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Running> e = it.next();
            Running r = e.getValue();
            Entity entity = mc.world.getEntityByID(e.getKey());
            if (!(entity instanceof EntityLivingBase) || !entity.isEntityAlive()) { it.remove(); continue; }
            if (r.cue != null && r.soundIn-- <= 0) {
                if (r.cue.volume > 0f) mc.world.playSound(entity.posX, entity.posY + entity.getEyeHeight(), entity.posZ,
                        r.cue.sound, SoundCategory.HOSTILE, r.cue.volume, r.cue.pitch, false);
                r.cue = null;
            }
            r.applier.tick();
            if (!r.applier.isActive()) it.remove();
        }
    }

    private static AnimationApplier active(EntityLivingBase entity) {
        if (RUNNING.isEmpty()) return null;
        Running r = RUNNING.get(entity.getEntityId());
        return r != null && r.applier.isActive() ? r.applier : null;
    }
}
