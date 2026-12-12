package com.bromax.bromaxbattle.client;

import com.bromax.bromaxbattle.BromaxBattle;
import com.bromax.bromaxbattle.overpower.network.OpNetwork;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import com.bromax.bromaxlib.animation.AnimationController;
import com.bromax.bromaxlib.animation.AnimationDefinition;
import com.bromax.bromaxlib.animation.AnimationRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderSpecificHandEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;

import java.util.HashSet;
import java.util.Set;

/** Guard key, the held guard pose (own and other players'), and the crosshair guard marks. */
@SideOnly(Side.CLIENT)
public final class GuardClient {
    public static final KeyBinding KEY = new KeyBinding("key.bromax_battle.guard", KeyConflictContext.IN_GAME,
            Keyboard.KEY_TAB, "key.categories.bromax_battle");
    static final ResourceLocation GUARD_ONE_HANDED = new ResourceLocation(BromaxBattle.MOD_ID, "guard_one_handed");
    static final ResourceLocation GUARD_TWO_HANDED = new ResourceLocation(BromaxBattle.MOD_ID, "guard_two_handed");

    private static final Set<Integer> GUARDING = new HashSet<>();
    /** Local player's guard raise/lower times, for the first-person ease. */
    private static long raisedAt = Long.MIN_VALUE / 2;
    private static long loweredAt = Long.MIN_VALUE / 2;
    private static final int EASE_TICKS = 4;
    // First-person guard placement (applied before vanilla's hand offset): blade across the lower
    // right, tip up-left short of the crosshair; the yaw turns its flat face to the light.
    public static float FP_X = -0.25f;
    public static float FP_Y = -0.20f;
    public static float FP_Z = -0.30f;
    public static float FP_ROLL = 40f;
    public static float FP_YAW = 35f;
    private static long cooldownStart;
    private static long cooldownUntil;

    public static void registerKey() {
        ClientRegistry.registerKeyBinding(KEY);
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null || mc.world == null) {
            GUARDING.clear();
            return;
        }
        while (KEY.isPressed()) {
            if (mc.currentScreen == null && com.bromax.bromaxbattle.config.BromaxBattleConfig.guard()) OpNetwork.sendToServer(new OpNetwork.GuardToggle());
        }
    }

    /** Server says a player's guard went up or down. */
    public static void receive(int entityId, boolean up, int cooldownTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null) return;
        Entity e = mc.world.getEntityByID(entityId);
        if (!(e instanceof EntityPlayer)) return;
        EntityPlayer player = (EntityPlayer) e;
        if (player == mc.player) {
            if (up) raisedAt = mc.world.getTotalWorldTime();
            else if (GUARDING.contains(entityId)) loweredAt = mc.world.getTotalWorldTime();
        }
        if (up) {
            GUARDING.add(entityId);
            AnimationDefinition pose = poseFor(player);
            if (pose != null) AnimationController.INSTANCE.hold(player.getUniqueID(), pose);
        } else {
            GUARDING.remove(entityId);
            for (ResourceLocation id : new ResourceLocation[]{GUARD_ONE_HANDED, GUARD_TWO_HANDED}) {
                AnimationDefinition pose = AnimationRegistry.INSTANCE.get(id);
                if (pose != null) AnimationController.INSTANCE.release(player.getUniqueID(), pose);
            }
            if (player == mc.player && cooldownTicks > 0) {
                cooldownStart = mc.world.getTotalWorldTime();
                cooldownUntil = cooldownStart + cooldownTicks;
            }
        }
    }

    private static AnimationDefinition poseFor(EntityPlayer player) {
        WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(player.getHeldItemMainhand());
        // Both hands on the grip only when the off hand is free
        boolean twoHanded = attrs != null && attrs.category.isTwoHanded() && player.getHeldItemOffhand().isEmpty();
        return AnimationRegistry.INSTANCE.get(twoHanded ? GUARD_TWO_HANDED : GUARD_ONE_HANDED);
    }

    public static boolean isGuarding(EntityPlayer player) {
        return GUARDING.contains(player.getEntityId());
    }

    /** First-person guard: eases the main-hand weapon across the view over EASE_TICKS, and back. */
    @SubscribeEvent
    public void onRenderHand(RenderSpecificHandEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.getHand() != EnumHand.MAIN_HAND || mc.world == null || mc.player == null || event.getItemStack().isEmpty()) return;
        float now = mc.world.getTotalWorldTime() + event.getPartialTicks();
        float w = isGuarding(mc.player)
                ? Math.min(1f, (now - raisedAt) / EASE_TICKS)
                : 1f - Math.min(1f, (now - loweredAt) / EASE_TICKS);
        if (w <= 0f) return;
        w = w * w * (3f - 2f * w); // smoothstep
        event.setCanceled(true);
        GlStateManager.pushMatrix();
        GlStateManager.translate(FP_X * w, FP_Y * w, FP_Z * w);
        GlStateManager.rotate(FP_ROLL * w, 0, 0, 1);
        if (FP_YAW != 0f) GlStateManager.rotate(FP_YAW * w, 0, 1, 0);
        mc.getItemRenderer().renderItemInFirstPerson(mc.player, event.getPartialTicks(), event.getInterpolatedPitch(),
                event.getHand(), event.getSwingProgress(), event.getItemStack(), event.getEquipProgress());
        GlStateManager.popMatrix();
    }

    /**
     * Brackets either side of the crosshair: bright while the guard is up, red and closing in while
     * it's recovering after a block.
     */
    static void renderMarks(int cx, int cy, float partialTick) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null || mc.world == null) return;
        int gap, color;
        if (isGuarding(mc.player)) {
            gap = 7;
            color = 0xFFE0E0E0;
        } else {
            float now = mc.world.getTotalWorldTime() + partialTick;
            if (now >= cooldownUntil) return;
            float left = (cooldownUntil - now) / Math.max(1f, cooldownUntil - cooldownStart);
            gap = 7 + Math.round(left * 4);
            color = 0xCCFF4444;
        }
        // [ ]: 1px uprights with 2px feet
        for (int side = -1; side <= 1; side += 2) {
            int x = cx + side * gap;
            Gui.drawRect(x, cy - 4, x + 1, cy + 5, color);
            int foot = side < 0 ? x : x - 1;
            Gui.drawRect(foot, cy - 4, foot + 2, cy - 3, color);
            Gui.drawRect(foot, cy + 4, foot + 2, cy + 5, color);
        }
    }
}
