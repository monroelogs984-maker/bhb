package com.bromax.bromaxbattle.client;

import com.bromax.bromaxbattle.BromaxBattle;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonConfiguration;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.SpeedModifier;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationFactory;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/**
 * Plays attacks through playerAnimator when assets/<ns>/player_animation holds an animation
 * with the attack's id. Attacks without one keep using BHB's own engine. The BHB state still
 * runs underneath (lunge, movement slow); only its rendering is suppressed.
 */
public final class PlayerAnim {
    private static final ResourceLocation LAYER =
            new ResourceLocation("bromax_battle", "attack");

    private static final ResourceLocation OFFHAND_LAYER =
            new ResourceLocation("bromax_battle", "offhand_attack");

    /** The off-hand swing's torso and legs, below the main layer so a main swing keeps its own. */
    private static final ResourceLocation OFFHAND_BODY_LAYER =
            new ResourceLocation("bromax_battle", "offhand_body");

    private PlayerAnim() {}

    public static void register() {
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(LAYER, 1500, p -> new ModifierLayer<IAnimation>());
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(OFFHAND_BODY_LAYER, 1400, p -> new ModifierLayer<IAnimation>());
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(OFFHAND_LAYER, 1600, p -> new ModifierLayer<IAnimation>());
    }

    @SuppressWarnings("unchecked")
    private static ModifierLayer<IAnimation> layer(AbstractClientPlayer player) {
        return (ModifierLayer<IAnimation>) PlayerAnimationAccess.getPlayerAssociatedData(player).get(LAYER);
    }

    private static ModifierLayer<IAnimation> layer(UUID id) {
        var level = Minecraft.getInstance().level;
        return level != null && level.getPlayerByUUID(id) instanceof AbstractClientPlayer p ? layer(p) : null;
    }

    /** Converted animations carry no sword angle, so BHB's grip still turns the weapon for them. */
    private static boolean posesItem(KeyframeAnimation data) {
        var item = data.getPart("rightItem");
        return item != null && !item.pitch.getKeyFrames().isEmpty();
    }

    /** Ticks of animation per game tick that make {@code id} last one cooldown, or 0 if not ours. */
    public static float fittedSpeed(AbstractClientPlayer player, ResourceLocation id, float variantSpeed) {
        KeyframeAnimation data = PlayerAnimationRegistry.getAnimation(id);
        if (data == null) return 0f;
        float cooldown = Math.max(1f, player.getCurrentItemAttackStrengthDelay() / Math.max(0.1f, variantSpeed));
        return data.stopTick / cooldown;
    }

    /** True while playerAnimator owns the weapon's angle too, so BHB's grip must stay off. */
    public static boolean ownsItem(AbstractClientPlayer player) {
        ModifierLayer<IAnimation> layer = layer(player);
        return layer != null && layer.isActive() && layer.getAnimation() instanceof ModifierLayer<?> m
                ? m.getAnimation() instanceof KeyframeAnimationPlayer k && posesItem(k.getData())
                : layer != null && layer.isActive() && layer.getAnimation() instanceof KeyframeAnimationPlayer k2 && posesItem(k2.getData());
    }

    public static boolean isActive(AbstractClientPlayer player) {
        ModifierLayer<IAnimation> layer = layer(player);
        return layer != null && layer.isActive();
    }

    /** First person shows only the weapons: the arms fill too much of the view. */
    private static final FirstPersonConfiguration FIRST_PERSON = new FirstPersonConfiguration(false, false, true, true);

    /** The ModifierLayer constructor leaves modifiers unlinked (inactive); addModifierLast links them. */
    private static ModifierLayer<IAnimation> timed(IAnimation anim, float speed) {
        var layer = new ModifierLayer<IAnimation>(anim);
        layer.addModifierLast(new SpeedModifier(speed));
        return layer;
    }

    @SuppressWarnings("unchecked")
    private static ModifierLayer<IAnimation> offhandLayer(AbstractClientPlayer player) {
        return (ModifierLayer<IAnimation>) PlayerAnimationAccess.getPlayerAssociatedData(player).get(OFFHAND_LAYER);
    }

    public static boolean isOffhandActive(AbstractClientPlayer player) {
        ModifierLayer<IAnimation> layer = offhandLayer(player);
        return layer != null && layer.isActive();
    }

    /**
     * Plays a weapon's swing on the off hand: the same file mirrored, keeping only the swinging arm
     * and its weapon, so a main-hand swing running at the same time is left alone.
     */
    public static void tryPlayOffhand(AbstractClientPlayer player, ResourceLocation id, float ticks) {
        KeyframeAnimation data = PlayerAnimationRegistry.getAnimation(id);
        if (data == null) return;
        ModifierLayer<IAnimation> layer = offhandLayer(player);
        if (layer == null) return;
        float speed = data.stopTick / Math.max(1f, ticks);
        var arm = data.mutableCopy();
        for (var part : java.util.List.of(arm.head, arm.body, arm.torso,
                arm.leftArm, arm.leftItem, arm.rightLeg, arm.leftLeg)) {
            part.setEnabled(false);
        }
        layer.setAnimation(mirrored(arm.build(), speed));

        @SuppressWarnings("unchecked")
        var bodyLayer = (ModifierLayer<IAnimation>) PlayerAnimationAccess.getPlayerAssociatedData(player).get(OFFHAND_BODY_LAYER);
        var body = data.mutableCopy();
        for (var part : java.util.List.of(body.rightArm, body.rightItem, body.leftArm, body.leftItem)) {
            part.setEnabled(false);
        }
        bodyLayer.setAnimation(mirrored(body.build(), speed));
        com.bromax.bromaxbattle.animation.AnimationController.INSTANCE
                .markOffhandExternal(player.getUUID(), data.endTick, data.stopTick);
        BromaxBattle.LOGGER.info("[BHB] playerAnimator off hand {} over {} ticks, active={}", id, ticks, layer.isActive());
    }

    private static ModifierLayer<IAnimation> mirrored(KeyframeAnimation data, float speed) {
        var anim = new KeyframeAnimationPlayer(data)
                .setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL)
                .setFirstPersonConfiguration(FIRST_PERSON);
        var timed = timed(anim, speed);
        timed.addModifierLast(new dev.kosmx.playerAnim.api.layered.modifier.MirrorModifier());
        return timed;
    }

    /** Whether the file angles the weapon itself. */
    public static boolean posesItem(ResourceLocation id) {
        KeyframeAnimation data = PlayerAnimationRegistry.getAnimation(id);
        return data != null && posesItem(data);
    }

    /** Plays the attack stretched or squeezed to exactly one weapon cooldown. */
    public static void tryPlay(AbstractClientPlayer player, ResourceLocation id, float variantSpeed) {
        KeyframeAnimation data = PlayerAnimationRegistry.getAnimation(id);
        if (data == null) return;
        ModifierLayer<IAnimation> layer = layer(player);
        if (layer == null) return;
        float cooldown = Math.max(1f, player.getCurrentItemAttackStrengthDelay() / Math.max(0.1f, variantSpeed));
        var anim = new KeyframeAnimationPlayer(data)
                .setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL)
                .setFirstPersonConfiguration(FIRST_PERSON);
        var timed = timed(anim, data.stopTick / cooldown);
        layer.setAnimation(timed);
        com.bromax.bromaxbattle.animation.AnimationController.INSTANCE
                .markExternal(player.getUUID(), data.endTick, data.stopTick);
        BromaxBattle.LOGGER.info("[BHB] playerAnimator {} over {} ticks, active={}", id, cooldown, layer.isActive());
    }

    /** Plays {@code id} stretched to exactly {@code ticks} game ticks (special attacks: same length for every weapon). */
    public static boolean playFixed(AbstractClientPlayer player, ResourceLocation id, int ticks) {
        KeyframeAnimation data = PlayerAnimationRegistry.getAnimation(id);
        if (data == null) return false;
        ModifierLayer<IAnimation> layer = layer(player);
        if (layer == null) return false;
        var anim = new KeyframeAnimationPlayer(data)
                .setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL)
                .setFirstPersonConfiguration(FIRST_PERSON);
        layer.setAnimation(timed(anim, data.stopTick / (float) Math.max(1, ticks)));
        com.bromax.bromaxbattle.animation.AnimationController.INSTANCE
                .markExternal(player.getUUID(), data.endTick, data.stopTick);
        return true;
    }

    /** Freezes a dummy player at {@code tick} for the preview tool. False if there is no such animation. */
    public static boolean pose(AbstractClientPlayer dummy, ResourceLocation id, int tick) {
        ModifierLayer<IAnimation> layer = layer(dummy);
        if (layer == null) return false;
        KeyframeAnimation data = PlayerAnimationRegistry.getAnimation(id);
        if (data == null) {
            layer.setAnimation(null);
            return false;
        }
        var frozen = new KeyframeAnimationPlayer(data, tick)
                .setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL)
                .setFirstPersonConfiguration(FIRST_PERSON);
        layer.setAnimation(timed(frozen, 0f));
        layer.setupAnim(0f);
        return true;
    }

    public static boolean isHandAuthored(ResourceLocation id) {
        KeyframeAnimation data = PlayerAnimationRegistry.getAnimation(id);
        return data != null && posesItem(data);
    }

    /** The ticks the swinging arm is keyed at, for the preview sheets. */
    public static float[] keyTicks(ResourceLocation id) {
        KeyframeAnimation data = PlayerAnimationRegistry.getAnimation(id);
        if (data == null) return new float[]{0};
        var keys = data.getPart("rightArm").pitch.getKeyFrames();
        float[] out = new float[keys.size()];
        for (int i = 0; i < out.length; i++) out[i] = keys.get(i).tick;
        return out;
    }

    public static boolean has(ResourceLocation id) {
        return PlayerAnimationRegistry.getAnimation(id) != null;
    }

    public static boolean isActive(UUID id) {
        ModifierLayer<IAnimation> layer = layer(id);
        return layer != null && layer.isActive();
    }

    public static void stop(UUID id) {
        ModifierLayer<IAnimation> layer = layer(id);
        if (layer != null) layer.setAnimation(null);
    }
}
