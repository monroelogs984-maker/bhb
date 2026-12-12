package com.bromax.bromaxbattle.combat;

import com.bromax.bromaxbattle.overpower.combat.OverpowerManager;
import com.bromax.bromaxbattle.overpower.config.OpConfig;
import com.bromax.bromaxbattle.overpower.network.OpNetwork;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.StartTracking;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The guard: the guard key raises the main-hand weapon like a shield. It stops one hit from the
 * front completely, then drops and can't be raised again for a short cooldown. Attacking with
 * either hand lowers it. A blocked hit still adds part of its Overpower pressure to the blocker.
 */
public final class GuardHandler {
    private static final Set<UUID> GUARDING = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Long> READY_AT = new ConcurrentHashMap<>();

    public static boolean isGuarding(EntityPlayer player) {
        return GUARDING.contains(player.getUniqueID());
    }

    /** A melee BHB weapon in the main hand. */
    public static boolean canGuard(EntityPlayer player) {
        if (player.isSpectator() || !player.isEntityAlive()) return false;
        WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(player.getHeldItemMainhand());
        return attrs != null && !attrs.category.isRanged();
    }

    public static void toggle(EntityPlayerMP player) {
        if (!com.bromax.bromaxbattle.config.BromaxBattleConfig.guard() && !isGuarding(player)) return;
        if (isGuarding(player)) {
            lower(player, 0);
            return;
        }
        Long ready = READY_AT.get(player.getUniqueID());
        if (ready != null && player.world.getTotalWorldTime() < ready) return;
        if (!canGuard(player)) return;
        GUARDING.add(player.getUniqueID());
        OpNetwork.guardState(player, true, 0);
    }

    /** Lowers the guard if it's up; {@code cooldownTicks} > 0 keeps it down that long. */
    public static void lower(EntityPlayerMP player, int cooldownTicks) {
        if (!GUARDING.remove(player.getUniqueID())) return;
        if (cooldownTicks > 0) READY_AT.put(player.getUniqueID(), player.world.getTotalWorldTime() + cooldownTicks);
        OpNetwork.guardState(player, false, cooldownTicks);
    }

    /** Vanilla shield rule: the hit's source must be in front of the player. */
    private static boolean fromFront(EntityPlayer player, DamageSource source) {
        Vec3d src = source.getDamageLocation();
        if (src == null) return false;
        Vec3d view = Vec3d.fromPitchYaw(0f, player.rotationYawHead);
        Vec3d to = src.subtractReverse(player.getPositionVector());
        to = new Vec3d(to.x, 0, to.z).normalize();
        return to.dotProduct(view) < 0;
    }

    /** Before Overpower's own damage handling (LOW), which a cancelled hit then skips. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onIncoming(LivingAttackEvent event) {
        if (!(event.getEntityLiving() instanceof EntityPlayerMP)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.getEntityLiving();
        if (!isGuarding(player)) return;
        DamageSource source = event.getSource();
        // Forge fires this before vanilla's own immunity checks; don't spend the guard on a hit that can't hurt
        if (event.getAmount() <= 0f || player.getHealth() <= 0f || player.isEntityInvulnerable(source)
                || player.capabilities.disableDamage && !source.canHarmInCreative()) return;
        if (source.isUnblockable() || !fromFront(player, source)) return;

        event.setCanceled(true);
        player.world.playSound(null, player.posX, player.posY, player.posZ,
                SoundEvents.ITEM_SHIELD_BLOCK, SoundCategory.PLAYERS, 1f, 0.8f + player.getRNG().nextFloat() * 0.4f);
        if (source.getImmediateSource() instanceof EntityLivingBase) {
            EntityLivingBase attacker = (EntityLivingBase) source.getImmediateSource();
            // As a shield does: push the attacker back
            attacker.knockBack(player, 0.5f, player.posX - attacker.posX, player.posZ - attacker.posZ);
        }
        OverpowerManager.onBlockedHit(player, source.getTrueSource());
        lower(player, OpConfig.GUARD_COOLDOWN_TICKS);
    }

    /** Switching to something that can't guard drops it. */
    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || GUARDING.isEmpty()) return;
        for (EntityPlayerMP p : FMLCommonHandler.instance().getMinecraftServerInstance().getPlayerList().getPlayers()) {
            if (GUARDING.contains(p.getUniqueID()) && !canGuard(p)) lower(p, 0);
        }
    }

    /** Players who start seeing a guarding player need the pose too. */
    @SubscribeEvent
    public void onStartTracking(StartTracking event) {
        if (event.getTarget() instanceof EntityPlayerMP && isGuarding((EntityPlayer) event.getTarget())
                && event.getEntityPlayer() instanceof EntityPlayerMP) {
            OpNetwork.sendToPlayer((EntityPlayerMP) event.getEntityPlayer(),
                    new OpNetwork.GuardState(event.getTarget().getEntityId(), true, 0));
        }
    }

    @SubscribeEvent
    public void onDeath(LivingDeathEvent event) {
        if (event.getEntityLiving() instanceof EntityPlayerMP) lower((EntityPlayerMP) event.getEntityLiving(), 0);
    }

    @SubscribeEvent
    public void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.player instanceof EntityPlayerMP) lower((EntityPlayerMP) event.player, 0);
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        GUARDING.remove(event.player.getUniqueID());
        READY_AT.remove(event.player.getUniqueID());
    }
}
