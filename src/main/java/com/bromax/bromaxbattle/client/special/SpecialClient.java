package com.bromax.bromaxbattle.client.special;

import com.bromax.bromaxbattle.client.PlayerAnim;
import com.bromax.bromaxbattle.config.BromaxBattleConfig;
import com.bromax.bromaxbattle.overpower.network.OpNetwork;
import com.bromax.bromaxbattle.special.SpecialAttack;
import com.bromax.bromaxbattle.special.Specials;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import com.bromax.bromaxlib.client.AttackHooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Special attacks on the client: hold the Special Attack key to charge (bar under the crosshair),
 * attack when it's full. Plays every player's specials (animation + client effects) as the server
 * announces them, and shows your own special's name.
 */
@SideOnly(Side.CLIENT)
public final class SpecialClient {
    public static final KeyBinding KEY = new KeyBinding("key.bromax_battle.special", KeyConflictContext.IN_GAME,
            Keyboard.KEY_LMENU, "key.categories.bromax_battle");

    private static boolean charging, readyPinged;
    private static long chargeStart, cooldownUntil, ownSpecialUntil, nameUntil;
    private static int cooldownTotal = 1;
    private static String name;

    private static final class Running {
        final EntityPlayer player; final SpecialAttack special; final long start;
        Running(EntityPlayer player, SpecialAttack special, long start) { this.player = player; this.special = special; this.start = start; }
    }
    private static final List<Running> RUNNING = new ArrayList<>();

    public static void register() {
        ClientRegistry.registerKeyBinding(KEY);
        MinecraftForge.EVENT_BUS.register(new SpecialClient());
        MinecraftForge.EVENT_BUS.register(SpecialFx.INSTANCE);
        // the attack button: unleashes a charged special; does nothing else while charging or mid-special
        AttackHooks.CLICK_FILTER.add(SpecialClient::allowClick);
    }

    private static long now() {
        Minecraft mc = Minecraft.getMinecraft();
        return mc.world == null ? 0 : mc.world.getTotalWorldTime();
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

    private static SpecialAttack mine(EntityPlayer player) {
        WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(player.getHeldItemMainhand());
        return attrs == null ? null : Specials.specialFor(player, BromaxBattleConfig.specialSlot(attrs.category));
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP player = mc.player;
        if (player == null || mc.world == null) {
            charging = false;
            RUNNING.clear();
            return;
        }
        if (mc.isGamePaused()) return;
        // own charging
        boolean down = KEY.isKeyDown() && mc.currentScreen == null;
        if (!charging && down && KEY.isPressed()) {
            if (mine(player) != null && now() >= cooldownUntil && now() >= ownSpecialUntil
                    && player.getCooledAttackStrength(0f) >= 1f && !player.isSpectator()) {
                charging = true;
                readyPinged = false;
                chargeStart = now();
                OpNetwork.sendToServer(new OpNetwork.SpecialCharge(true));
            }
        }
        while (KEY.isPressed()) { }
        if (charging && (!down || mine(player) == null)) {
            charging = false;
            OpNetwork.sendToServer(new OpNetwork.SpecialCharge(false));
        }
        if (charging) {
            float p = progress();
            if (p >= 1f && !readyPinged) {
                readyPinged = true;
                player.playSound(SoundEvents.BLOCK_NOTE_CHIME, 1.0f, 1.4f);
                player.playSound(SoundEvents.ITEM_ARMOR_EQUIP_CHAIN, 0.8f, 0.8f);
            }
            // the weapon gathers light while charging
            if (mc.world.getTotalWorldTime() % 2 == 0) {
                Vec3d at = SpecialFx.weaponPoint(player, 1.1f, 0.5f, 0.35f);
                EnumParticleTypes dust = p >= 1f ? EnumParticleTypes.END_ROD : EnumParticleTypes.ENCHANTMENT_TABLE;
                for (int i = 0; i < (p >= 1f ? 2 : 1); i++) {
                    mc.world.spawnParticle(dust, at.x + (Math.random() - 0.5) * 0.6, at.y + (Math.random() - 0.5) * 0.6,
                            at.z + (Math.random() - 0.5) * 0.6, 0, 0.01, 0);
                }
            }
        }
        // everyone's running specials: client steps
        long t0 = now();
        for (Iterator<Running> it = RUNNING.iterator(); it.hasNext(); ) {
            Running r = it.next();
            long t = t0 - r.start;
            if (t > r.special.duration || r.player.isDead) { it.remove(); continue; }
            for (SpecialAttack.Step s : r.special.steps) {
                if (s.tick() != t || s.server()) continue;
                runClientStep(mc, r.player, s);
            }
        }
    }

    private static EnumParticleTypes particle(String name) {
        int colon = name.indexOf(':');
        EnumParticleTypes t = EnumParticleTypes.getByName(colon >= 0 ? name.substring(colon + 1) : name);
        return t == null ? EnumParticleTypes.FLAME : t;
    }

    private static void runClientStep(Minecraft mc, EntityPlayer user, SpecialAttack.Step s) {
        switch (s.type()) {
            case "shake": {
                float k = 1f;
                if (user != mc.player) {
                    double d = user.getDistance(mc.player);
                    if (d > 12) return;
                    k = 0.5f * (float) (1 - d / 12);
                }
                SpecialFx.shake(s.f("strength", 0.5f) * k, s.i("ticks", 6));
                break;
            }
            case "flames":
                SpecialFx.trail(user, particle(s.s("particle", "flame")), s.i("ticks", 10), s.f("height", 2.5f),
                        s.f("forward", 0.4f), s.f("side", 0.3f), s.i("count", 3));
                break;
            case "upheaval":
                SpecialFx.upheaval(user, s.f("forward", 2f), s.f("radius", 4f), s.f("arc", 140f), s.i("ticks", 50), s.f("height", 0.9f));
                break;
            case "ghost":
                SpecialFx.ghost(user, s.s("mode", "boomerang"), s.args().has("block") ? s.s("block", null) : null,
                        s.i("ticks", 16), s.f("distance", 6f), s.f("height", 1.2f), s.i("count", 1), s.f("spread", 0f));
                break;
            default:
                break;
        }
    }

    private static boolean allowClick(Minecraft mc) {
        EntityPlayerSP player = mc.player;
        if (player == null) return true;
        if (charging && progress() >= 1f) {
            charging = false;
            int target = mc.objectMouseOver != null && mc.objectMouseOver.typeOfHit == RayTraceResult.Type.ENTITY
                    && mc.objectMouseOver.entityHit != null ? mc.objectMouseOver.entityHit.getEntityId() : -1;
            WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(player.getHeldItemMainhand());
            OpNetwork.sendToServer(new OpNetwork.SpecialUnleash(attrs == null ? 0 : BromaxBattleConfig.specialSlot(attrs.category), target));
            return false;
        }
        return !blocksAttacks();
    }

    /** Server: a special starts for {@code entityId}. */
    public static void start(int entityId, String specialId) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null) return;
        Entity ent = mc.world.getEntityByID(entityId);
        SpecialAttack special = SpecialAttack.get(new ResourceLocation(specialId));
        if (!(ent instanceof AbstractClientPlayer) || special == null) return;
        AbstractClientPlayer player = (AbstractClientPlayer) ent;
        PlayerAnim.playFixed(player, special.animation, special.duration);
        RUNNING.removeIf(r -> r.player == player);
        RUNNING.add(new Running(player, special, now()));
        if (player == mc.player) {
            charging = false;
            ownSpecialUntil = now() + special.duration;
            name = I18n.format(special.nameKey());
            nameUntil = now() + Math.max(40, special.duration);
        }
    }

    /** Server: whether it still counts us as charging, and the special cooldown. */
    public static void state(boolean serverCharging, int cooldownLeft, int total) {
        if (charging && !serverCharging) charging = false; // refused or broken (Overpowered)
        cooldownUntil = now() + cooldownLeft;
        cooldownTotal = Math.max(1, total);
    }

    @SubscribeEvent
    public void onOverlay(RenderGameOverlayEvent.Post e) {
        if (e.getType() != RenderGameOverlayEvent.ElementType.CROSSHAIRS) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null || mc.world == null || mc.gameSettings.hideGUI) return;
        ScaledResolution res = e.getResolution();
        int cx = res.getScaledWidth() / 2, cy = res.getScaledHeight() / 2;
        long now = now();

        if (name != null && now < nameUntil) {
            float left = nameUntil - now - e.getPartialTicks();
            int alpha = (int) (255 * Math.min(1f, left / 8f));
            if (alpha > 8) {
                GlStateManager.pushMatrix();
                GlStateManager.translate(cx, cy - 48, 0);
                GlStateManager.scale(2f, 2f, 1f);
                GlStateManager.enableBlend();
                String text = TextFormatting.BOLD + name;
                mc.fontRenderer.drawStringWithShadow(text, -mc.fontRenderer.getStringWidth(text) / 2f, 0, (alpha << 24) | 0xFFC040);
                GlStateManager.disableBlend();
                GlStateManager.popMatrix();
            }
        }

        if (mine(mc.player) == null) return;
        int x = cx - 10, y = cy + 14;
        if (charging) {
            float p = progress();
            Gui.drawRect(x - 1, y - 1, x + 21, y + 3, 0x90000000);
            boolean ready = p >= 1f;
            int colour = ready ? ((now / 3) % 2 == 0 ? 0xFFFFFFFF : 0xFFFFC040) : 0xFFE0A030;
            Gui.drawRect(x, y, x + Math.round(20 * p), y + 2, colour);
        } else if (now < cooldownUntil) {
            float p = 1f - (cooldownUntil - now) / (float) cooldownTotal;
            Gui.drawRect(x - 1, y - 1, x + 21, y + 3, 0x60000000);
            Gui.drawRect(x, y, x + Math.round(20 * p), y + 2, 0xFF6080C0);
        }
    }

    private SpecialClient() {}
}
