package com.bromax.bromaxbattle.client.special;

import com.bromax.bromaxbattle.client.PlayerAnim;
import com.bromax.bromaxbattle.config.BromaxBattleConfig;
import com.bromax.bromaxbattle.overpower.network.OpNetwork;
import com.bromax.bromaxbattle.special.SpecialAttack;
import com.bromax.bromaxbattle.special.Specials;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Special attacks on the client: hold the Special Attack key to charge (bar under the crosshair),
 * attack when it's full. Plays every player's specials (animation + client effects) as the server
 * announces them, and shows your own special's name.
 */
public final class SpecialClient {
    public static final KeyMapping KEY = new KeyMapping("key.bromax_battle.special", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT, "key.categories.bromax_battle");

    private static boolean charging, readyPinged;
    private static long chargeStart, cooldownUntil, ownSpecialUntil, nameUntil;
    private static int cooldownTotal = 1;
    private static Component name;

    private record Running(Player player, SpecialAttack special, long start) {}
    private static final List<Running> RUNNING = new ArrayList<>();

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(KEY));
        MinecraftForge.EVENT_BUS.addListener(SpecialClient::onTick);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH, SpecialClient::onInput);
        MinecraftForge.EVENT_BUS.addListener(SpecialClient::onLayer);
        SpecialFx.register();
    }

    private static long now() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0 : mc.level.getGameTime();
    }

    public static boolean isCharging() { return charging; }

    /** Charging or in your own special: normal attacks wait. */
    public static boolean blocksAttacks() {
        return charging || now() < ownSpecialUntil;
    }

    private static float progress() {
        int need = Math.max(1, BromaxBattleConfig.specialChargeTicks());
        return Math.min(1f, (now() - chargeStart) / (float) need);
    }

    private static SpecialAttack mine(Player player) {
        WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(player.getMainHandItem());
        return attrs == null ? null : Specials.specialFor(player, BromaxBattleConfig.specialSlot(attrs.category));
    }

    private static void onTick(net.minecraftforge.event.TickEvent.ClientTickEvent e) {
        if (e.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || mc.level == null) {
            charging = false;
            RUNNING.clear();
            return;
        }
        // own charging
        boolean down = KEY.isDown() && mc.screen == null;
        if (!charging && down && KEY.consumeClick()) {
            if (mine(player) != null && now() >= cooldownUntil && now() >= ownSpecialUntil
                    && player.getAttackStrengthScale(0f) >= 1f && !player.isSpectator()) {
                charging = true;
                readyPinged = false;
                chargeStart = now();
                com.bromax.bromaxbattle.overpower.network.OpNetwork.sendToServer(new OpNetwork.SpecialCharge(true));
            }
        }
        while (KEY.consumeClick()) { }
        if (charging && (!down || mine(player) == null)) {
            charging = false;
            com.bromax.bromaxbattle.overpower.network.OpNetwork.sendToServer(new OpNetwork.SpecialCharge(false));
        }
        if (charging) {
            float p = progress();
            if (p >= 1f && !readyPinged) {
                readyPinged = true;
                player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0f, 1.4f);
                player.playSound(SoundEvents.ARMOR_EQUIP_CHAIN, 0.8f, 0.8f);
            }
            // the weapon gathers light while charging
            if (mc.level.getGameTime() % 2 == 0) {
                Vec3 at = SpecialFx.weaponPoint(player, 1.1f, 0.5f, 0.35f);
                ParticleOptions dust = p >= 1f ? ParticleTypes.END_ROD : ParticleTypes.ENCHANT;
                for (int i = 0; i < (p >= 1f ? 2 : 1); i++) {
                    mc.level.addParticle(dust, at.x + (Math.random() - 0.5) * 0.6, at.y + (Math.random() - 0.5) * 0.6,
                            at.z + (Math.random() - 0.5) * 0.6, 0, 0.01, 0);
                }
            }
        }
        // everyone's running specials: client steps
        long t0 = now();
        for (Iterator<Running> it = RUNNING.iterator(); it.hasNext(); ) {
            Running r = it.next();
            long t = t0 - r.start();
            if (t > r.special().duration || r.player().isRemoved()) { it.remove(); continue; }
            for (SpecialAttack.Step s : r.special().steps) {
                if (s.tick() != t || s.server()) continue;
                runClientStep(mc, r.player(), s);
            }
        }
    }

    private static void runClientStep(Minecraft mc, Player user, SpecialAttack.Step s) {
        switch (s.type()) {
            case "shake" -> {
                float k = 1f;
                if (user != mc.player) {
                    double d = user.distanceTo(mc.player);
                    if (d > 12) return;
                    k = 0.5f * (float) (1 - d / 12);
                }
                SpecialFx.shake(s.f("strength", 0.5f) * k, s.i("ticks", 6));
            }
            case "flames" -> {
                var type = BuiltInRegistries.PARTICLE_TYPE.get(new ResourceLocation(s.s("particle", "minecraft:flame")));
                if (type instanceof ParticleOptions opt) SpecialFx.trail(user, opt, s.i("ticks", 10), s.f("height", 2.5f),
                        s.f("forward", 0.4f), s.f("side", 0.3f), s.i("count", 3));
            }
            case "upheaval" -> SpecialFx.upheaval(user, s.f("forward", 2f), s.f("radius", 4f), s.f("arc", 140f),
                    s.i("ticks", 50), s.f("height", 0.9f));
            case "ghost" -> SpecialFx.ghost(user, s.s("mode", "boomerang"), s.args().has("block") ? s.s("block", null) : null,
                    s.i("ticks", 16), s.f("distance", 6f), s.f("height", 1.2f), s.i("count", 1), s.f("spread", 0f));
            default -> { }
        }
    }

    /** The attack button: unleashes a charged special; does nothing else while charging or mid-special. */
    private static void onInput(InputEvent.InteractionKeyMappingTriggered e) {
        if (!e.isAttack()) return;
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null) return;
        if (charging && progress() >= 1f) {
            e.setCanceled(true);
            e.setSwingHand(false);
            charging = false;
            int target = mc.hitResult instanceof EntityHitResult ehr && mc.hitResult.getType() == HitResult.Type.ENTITY
                    ? ehr.getEntity().getId() : -1;
            WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(player.getMainHandItem());
            com.bromax.bromaxbattle.overpower.network.OpNetwork.sendToServer(new OpNetwork.SpecialUnleash(attrs == null ? 0 : BromaxBattleConfig.specialSlot(attrs.category), target));
        } else if (blocksAttacks()) {
            e.setCanceled(true);
            e.setSwingHand(false);
        }
    }

    /** Server: a special starts for {@code entityId}. */
    public static void start(int entityId, String specialId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity ent = mc.level.getEntity(entityId);
        SpecialAttack special = SpecialAttack.get(new ResourceLocation(specialId));
        if (!(ent instanceof AbstractClientPlayer player) || special == null) return;
        PlayerAnim.playFixed(player, special.animation, special.duration);
        RUNNING.removeIf(r -> r.player() == player);
        RUNNING.add(new Running(player, special, now()));
        if (player == mc.player) {
            charging = false;
            ownSpecialUntil = now() + special.duration;
            name = Component.translatable(special.nameKey());
            nameUntil = now() + Math.max(40, special.duration);
        }
    }

    /** Server: whether it still counts us as charging, and the special cooldown. */
    public static void state(boolean serverCharging, int cooldownLeft, int total) {
        if (charging && !serverCharging) charging = false; // refused or broken (Overpowered)
        cooldownUntil = now() + cooldownLeft;
        cooldownTotal = Math.max(1, total);
    }

    private static void onLayer(RenderGuiOverlayEvent.Post e) {
        if (!VanillaGuiOverlay.CROSSHAIR.id().equals(e.getOverlay().id())) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) return;
        GuiGraphics g = e.getGuiGraphics();
        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
        long now = now();

        if (name != null && now < nameUntil) {
            float left = nameUntil - now - e.getPartialTick();
            int alpha = (int) (255 * Math.min(1f, left / 8f));
            if (alpha > 8) {
                g.pose().pushPose();
                g.pose().translate(cx, cy - 48, 0);
                g.pose().scale(2f, 2f, 1f);
                Component text = name.copy().withStyle(ChatFormatting.BOLD);
                g.drawString(mc.font, text, -mc.font.width(text) / 2, 0, (alpha << 24) | 0xFFC040, true);
                g.pose().popPose();
            }
        }

        if (mine(mc.player) == null) return;
        int x = cx - 10, y = cy + 14;
        if (charging) {
            float p = progress();
            g.fill(x - 1, y - 1, x + 21, y + 3, 0x90000000);
            boolean ready = p >= 1f;
            int colour = ready ? ((now / 3) % 2 == 0 ? 0xFFFFFFFF : 0xFFFFC040) : 0xFFE0A030;
            g.fill(x, y, x + Math.round(20 * p), y + 2, colour);
        } else if (now < cooldownUntil) {
            float p = 1f - (cooldownUntil - now) / (float) cooldownTotal;
            g.fill(x - 1, y - 1, x + 21, y + 3, 0x60000000);
            g.fill(x, y, x + Math.round(20 * p), y + 2, 0xFF6080C0);
        }
    }

    private SpecialClient() {}
}
