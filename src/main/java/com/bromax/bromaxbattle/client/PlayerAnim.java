package com.bromax.bromaxbattle.client;

import com.bromax.bromaxbattle.BromaxBattle;
import com.bromax.bromaxlib.playeranim.api.IPlayable;
import com.bromax.bromaxlib.playeranim.api.firstPerson.FirstPersonConfiguration;
import com.bromax.bromaxlib.playeranim.api.firstPerson.FirstPersonMode;
import com.bromax.bromaxlib.playeranim.api.layered.IAnimation;
import com.bromax.bromaxlib.playeranim.api.layered.KeyframeAnimationPlayer;
import com.bromax.bromaxlib.playeranim.api.layered.ModifierLayer;
import com.bromax.bromaxlib.playeranim.api.layered.modifier.MirrorModifier;
import com.bromax.bromaxlib.playeranim.api.layered.modifier.SpeedModifier;
import com.bromax.bromaxlib.playeranim.core.data.KeyframeAnimation;
import com.bromax.bromaxlib.playeranim.impl.PlayerAnimClient;
import com.bromax.bromaxlib.playeranim.minecraftApi.PlayerAnimationAccess;
import com.bromax.bromaxlib.playeranim.minecraftApi.PlayerAnimationFactory;
import com.bromax.bromaxlib.playeranim.minecraftApi.PlayerAnimationRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Plays attacks through BROMAX's Lib's playerAnimator port when assets/bromax_battle/player_animations
 * holds an animation with the attack's id (the same files as BHB 3.0.0 on 1.21.1). The lib's old
 * engine still runs underneath for lunge and movement; its rendering is switched off.
 */
@SideOnly(Side.CLIENT)
public final class PlayerAnim {
    private static final ResourceLocation LAYER = new ResourceLocation(BromaxBattle.MOD_ID, "attack");
    private static final ResourceLocation OFFHAND_LAYER = new ResourceLocation(BromaxBattle.MOD_ID, "offhand_attack");
    /** The off-hand swing's torso and legs, below the main layer so a main swing keeps its own. */
    private static final ResourceLocation OFFHAND_BODY_LAYER = new ResourceLocation(BromaxBattle.MOD_ID, "offhand_body");

    /** First person shows only the weapons: the arms fill too much of the view. */
    private static final FirstPersonConfiguration FIRST_PERSON = new FirstPersonConfiguration(false, false, true, true);

    /** What a player is swinging, for WeaponAim's timing. */
    static final class Swing {
        final ResourceLocation id; final long start; final float speed;
        Swing(ResourceLocation id, long start, float speed) { this.id = id; this.start = start; this.speed = speed; }
    }

    private static final Map<UUID, Swing> MAIN = new HashMap<>();
    private static final Map<UUID, Swing> OFF = new HashMap<>();

    private PlayerAnim() {}

    public static void register() {
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(LAYER, 1500, p -> new ModifierLayer<IAnimation>());
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(OFFHAND_BODY_LAYER, 1400, p -> new ModifierLayer<IAnimation>());
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(OFFHAND_LAYER, 1600, p -> new ModifierLayer<IAnimation>());
        // from the eyes most of a swing sits below or beside the view (same values as 1.21.1)
        PlayerAnimClient.firstPersonForward = Double.parseDouble(System.getProperty("bhb.fp.forward", "0.45"));
        PlayerAnimClient.firstPersonDown = Double.parseDouble(System.getProperty("bhb.fp.down", "0.05"));
    }

    @SuppressWarnings("unchecked")
    private static ModifierLayer<IAnimation> layer(AbstractClientPlayer player, ResourceLocation id) {
        return (ModifierLayer<IAnimation>) PlayerAnimationAccess.getPlayerAssociatedData(player).get(id);
    }

    private static KeyframeAnimation data(ResourceLocation id) {
        IPlayable playable = PlayerAnimationRegistry.getAnimation(id);
        return playable instanceof KeyframeAnimation ? (KeyframeAnimation) playable : null;
    }

    public static boolean has(ResourceLocation id) {
        return data(id) != null;
    }

    public static boolean isActive(AbstractClientPlayer player) {
        ModifierLayer<IAnimation> layer = layer(player, LAYER);
        return layer != null && layer.isActive();
    }

    public static boolean isOffhandActive(AbstractClientPlayer player) {
        ModifierLayer<IAnimation> layer = layer(player, OFFHAND_LAYER);
        return layer != null && layer.isActive();
    }

    /** The modifier constructor leaves modifiers unlinked (inactive); addModifierLast links them. */
    private static ModifierLayer<IAnimation> timed(IAnimation anim, float speed) {
        ModifierLayer<IAnimation> layer = new ModifierLayer<>(anim);
        layer.addModifierLast(new SpeedModifier(speed));
        return layer;
    }

    private static KeyframeAnimationPlayer player(KeyframeAnimation data) {
        KeyframeAnimationPlayer anim = new KeyframeAnimationPlayer(data);
        anim.setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL);
        anim.setFirstPersonConfiguration(FIRST_PERSON);
        return anim;
    }

    private static long now() {
        return Minecraft.getMinecraft().world == null ? 0L : Minecraft.getMinecraft().world.getTotalWorldTime();
    }

    /** Plays the attack stretched or squeezed to {@code ticks}. False if there is no such animation. */
    public static boolean tryPlay(AbstractClientPlayer player, ResourceLocation id, float ticks) {
        KeyframeAnimation data = data(id);
        ModifierLayer<IAnimation> layer = layer(player, LAYER);
        if (data == null || layer == null) return false;
        float speed = data.stopTick / Math.max(1f, ticks);
        layer.setAnimation(timed(player(data), speed));
        MAIN.put(player.getUniqueID(), new Swing(id, now(), speed));
        return true;
    }

    /** Plays {@code id} stretched to exactly {@code ticks} game ticks (special attacks: same length for every weapon). */
    public static boolean playFixed(AbstractClientPlayer player, ResourceLocation id, int ticks) {
        KeyframeAnimation data = data(id);
        ModifierLayer<IAnimation> layer = layer(player, LAYER);
        if (data == null || layer == null) return false;
        float speed = data.stopTick / (float) Math.max(1, ticks);
        layer.setAnimation(timed(player(data), speed));
        MAIN.put(player.getUniqueID(), new Swing(id, now(), speed));
        com.bromax.bromaxlib.animation.AnimationController.INSTANCE.markExternal(player.getUniqueID());
        return true;
    }

    /**
     * Plays a weapon's swing on the off hand: the same file mirrored, keeping only the swinging arm and
     * its weapon on one layer and the torso and legs on a lower one, so a main-hand swing keeps its own.
     */
    public static boolean tryPlayOffhand(AbstractClientPlayer player, ResourceLocation id, float ticks) {
        KeyframeAnimation data = data(id);
        ModifierLayer<IAnimation> layer = layer(player, OFFHAND_LAYER);
        ModifierLayer<IAnimation> bodyLayer = layer(player, OFFHAND_BODY_LAYER);
        if (data == null || layer == null || bodyLayer == null) return false;
        float speed = data.stopTick / Math.max(1f, ticks);

        KeyframeAnimation.AnimationBuilder arm = data.mutableCopy();
        for (KeyframeAnimation.StateCollection part : new KeyframeAnimation.StateCollection[]{
                arm.head, arm.body, arm.torso, arm.leftArm, arm.leftItem, arm.rightLeg, arm.leftLeg}) {
            part.setEnabled(false);
        }
        layer.setAnimation(mirrored(arm.build(), speed));

        KeyframeAnimation.AnimationBuilder body = data.mutableCopy();
        for (KeyframeAnimation.StateCollection part : new KeyframeAnimation.StateCollection[]{
                body.rightArm, body.rightItem, body.leftArm, body.leftItem}) {
            part.setEnabled(false);
        }
        bodyLayer.setAnimation(mirrored(body.build(), speed));
        OFF.put(player.getUniqueID(), new Swing(id, now(), speed));
        return true;
    }

    private static ModifierLayer<IAnimation> mirrored(KeyframeAnimation data, float speed) {
        ModifierLayer<IAnimation> timed = timed(player(data), speed);
        timed.addModifierLast(new MirrorModifier());
        return timed;
    }

    /** The swing playing on a hand, or null once its layer has finished. */
    static Swing swing(AbstractClientPlayer player, boolean offhand) {
        if (!(offhand ? isOffhandActive(player) : isActive(player))) return null;
        return (offhand ? OFF : MAIN).get(player.getUniqueID());
    }

    /** Animation ticks into the swing, smoothed by the frame's partial tick. */
    static float tick(Swing swing, float partialTicks) {
        return Math.max(0f, (now() - swing.start + partialTicks) * swing.speed);
    }
}
