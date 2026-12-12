package com.bromax.bromaxbattle.client;

import com.bromax.bromaxbattle.combat.CombatSounds;
import com.bromax.bromaxbattle.mobs.MobAttacks;
import com.bromax.bromaxbattle.overpower.network.OpNetwork;
import com.bromax.bromaxbattle.weapon.AttackDefinition;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.MirrorModifier;
import dev.kosmx.playerAnim.api.layered.modifier.SpeedModifier;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.core.util.Vec3f;
import dev.kosmx.playerAnim.impl.animation.AnimationApplier;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Plays BHB swings on mobs (features.mobAttacks). The same playerAnimator files players use, run
 * through playerAnimator's own applier but posed onto the mob's model by BHB: humanoid models
 * (zombies, skeletons, piglins) and models with the usual part names (illagers). Mobs whose model
 * has neither just don't animate; the hit timing is the server's either way.
 */
@EventBusSubscriber(modid = "bromax_battle", value = Dist.CLIENT)
public final class MobAnim {
    private static final class Running {
        final AnimationApplier applier;
        CombatSounds.Cue cue;
        int soundIn;
        Running(AnimationApplier applier) { this.applier = applier; }
    }

    private static final Map<Integer, Running> RUNNING = new HashMap<>();

    private MobAnim() {}

    public static void receive(OpNetwork.MobSwing p) {
        var level = Minecraft.getInstance().level;
        if (level == null || !(level.getEntity(p.entityId()) instanceof Mob mob)) return;
        WeaponAttributes attrs = MobAttacks.movesFor(mob.getMainHandItem());
        if (attrs == null) return;
        AttackDefinition attack = attrs.attacks.get(Math.max(0, Math.min(p.variant(), attrs.attacks.size() - 1)));
        if (attack.animation == null
                || !(PlayerAnimationRegistry.getAnimation(attack.animation) instanceof KeyframeAnimation data)) return;
        var layer = new ModifierLayer<IAnimation>(new KeyframeAnimationPlayer(data));
        layer.addModifierLast(new SpeedModifier(data.stopTick / (float) Math.max(1, p.ticks())));
        if (mob.isLeftHanded()) layer.addModifierLast(new MirrorModifier());
        Running r = new Running(new AnimationApplier(layer));
        r.cue = CombatSounds.swing(attrs.category, attack, mob.getRandom());
        r.soundIn = Math.max(0, p.hit() - 2);
        RUNNING.put(mob.getId(), r);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (RUNNING.isEmpty() || mc.isPaused()) return;
        if (mc.level == null) { RUNNING.clear(); return; }
        for (Iterator<Map.Entry<Integer, Running>> it = RUNNING.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            Running r = e.getValue();
            var entity = mc.level.getEntity(e.getKey());
            if (!(entity instanceof LivingEntity living) || !living.isAlive()) { it.remove(); continue; }
            if (r.cue != null && r.soundIn-- <= 0) {
                if (r.cue.volume() > 0f) mc.level.playLocalSound(living.getX(), living.getEyeY(), living.getZ(),
                        r.cue.sound(), SoundSource.HOSTILE, r.cue.volume(), r.cue.pitch(), false);
                r.cue = null;
            }
            r.applier.tick();
            if (!r.applier.isActive()) it.remove();
        }
    }

    private static AnimationApplier active(LivingEntity entity) {
        if (entity instanceof Player || RUNNING.isEmpty()) return null;
        Running r = RUNNING.get(entity.getId());
        return r != null && r.applier.isActive() ? r.applier : null;
    }

    /** After the model's own setupAnim: the swing overrides the parts it keys. */
    public static void pose(LivingEntity entity, EntityModel<?> model, float partialTick) {
        AnimationApplier a = active(entity);
        if (a == null) return;
        a.setTickDelta(partialTick);
        if (model instanceof HumanoidModel<?> m) {
            a.updatePart("head", m.head);
            a.updatePart("leftArm", m.leftArm);
            a.updatePart("rightArm", m.rightArm);
            a.updatePart("leftLeg", m.leftLeg);
            a.updatePart("rightLeg", m.rightLeg);
            a.updatePart("torso", m.body);
            m.hat.copyFrom(m.head);
            if (m instanceof PlayerModel<?> p) {
                p.jacket.copyFrom(p.body);
                p.leftSleeve.copyFrom(p.leftArm);
                p.rightSleeve.copyFrom(p.rightArm);
                p.leftPants.copyFrom(p.leftLeg);
                p.rightPants.copyFrom(p.rightLeg);
            }
        } else if (model instanceof HierarchicalModel<?> h) {
            ModelPart root = h.root();
            part(a, root, "head", "head");
            part(a, root, "left_arm", "leftArm");
            part(a, root, "right_arm", "rightArm");
            part(a, root, "left_leg", "leftLeg");
            part(a, root, "right_leg", "rightLeg");
            part(a, root, "body", "torso");
            // illagers: the crossed-arms part hides while the real arms swing
            if (root.hasChild("arms") && root.hasChild("right_arm") && root.hasChild("left_arm")) {
                root.getChild("arms").visible = false;
                root.getChild("right_arm").visible = true;
                root.getChild("left_arm").visible = true;
            }
        }
    }

    private static void part(AnimationApplier a, ModelPart root, String child, String name) {
        if (root.hasChild(child)) a.updatePart(name, root.getChild(child));
    }

    /** End of setupRotations: whole-body lean, turn and spin (playerAnimator's "body"). */
    public static void body(LivingEntity entity, PoseStack pose, float partialTick) {
        AnimationApplier a = active(entity);
        if (a == null) return;
        a.setTickDelta(partialTick);
        Vec3f scale = a.get3DTransform("body", TransformType.SCALE, new Vec3f(1f, 1f, 1f));
        pose.scale(scale.getX(), scale.getY(), scale.getZ());
        Vec3f pos = a.get3DTransform("body", TransformType.POSITION, Vec3f.ZERO);
        pose.translate(pos.getX(), pos.getY() + 0.7, pos.getZ());
        Vec3f rot = a.get3DTransform("body", TransformType.ROTATION, Vec3f.ZERO);
        pose.mulPose(Axis.ZP.rotation(rot.getZ()));
        pose.mulPose(Axis.YP.rotation(rot.getY()));
        pose.mulPose(Axis.XP.rotation(rot.getX()));
        pose.translate(0.0, -0.7, 0.0);
    }

    /** In ItemInHandLayer, at the hand: the file's weapon angle (playerAnimator's "rightItem"/"leftItem"). */
    public static void item(LivingEntity entity, HumanoidArm arm, PoseStack pose) {
        AnimationApplier a = active(entity);
        if (a == null) return;
        String name = arm == HumanoidArm.LEFT ? "leftItem" : "rightItem";
        Vec3f scale = a.get3DTransform(name, TransformType.SCALE, new Vec3f(1f, 1f, 1f));
        Vec3f rot = a.get3DTransform(name, TransformType.ROTATION, Vec3f.ZERO);
        Vec3f pos = a.get3DTransform(name, TransformType.POSITION, Vec3f.ZERO).scale(0.0625f);
        pose.scale(scale.getX(), scale.getY(), scale.getZ());
        pose.translate(pos.getX(), pos.getY(), pos.getZ());
        pose.mulPose(Axis.ZP.rotation(rot.getZ()));
        pose.mulPose(Axis.YP.rotation(rot.getY()));
        pose.mulPose(Axis.XP.rotation(rot.getX()));
    }
}
