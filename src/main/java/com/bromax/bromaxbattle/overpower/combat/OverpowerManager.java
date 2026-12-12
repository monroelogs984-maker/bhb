package com.bromax.bromaxbattle.overpower.combat;

import com.bromax.bromaxbattle.api.BhbHitEvent;
import com.bromax.bromaxbattle.combat.CombatHandler;
import com.bromax.bromaxbattle.combat.GuardHandler;
import com.bromax.bromaxbattle.overpower.config.OpConfig;
import com.bromax.bromaxbattle.overpower.network.OpNetwork;
import com.bromax.bromaxbattle.overpower.profile.ProfileRegistry;
import com.bromax.bromaxbattle.overpower.profile.WeaponProfile;
import com.bromax.bromaxbattle.overpower.registry.OpRegistries;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.Arrays;

/**
 * Server-side Overpower rules.
 *
 *  - A player's BHB hit adds pressure to the target (weapon Overpower level, heavy/light/crit,
 *    attacker power vs target resistance, bosses resist) and relieves some of the player's own.
 *  - A mob's hit adds pressure to the player; ordinary mobs can't push past a cap, so only elites
 *    and bosses can fully overpower a player.
 *  - At 100 the bar breaks: Overpowered (slowness + weakness) or, for bosses, Exposed + a stagger,
 *    plus the only knockback the system deals; the bar resets.
 *  - Pressure drains after a short pause (players drain fast).
 *  - Glare Strike: a player under enough pressure who takes a hit gets a short window; attacking
 *    that attacker inside it replaces the attack with a Glare Strike: the attacker is staggered,
 *    the player holds a show-off pose taking reduced damage, then a heavy thrust (same damage for
 *    every weapon) that resets the player's bar and loads the attacker's.
 */
public class OverpowerManager {

    // -------------------------------------------------------------------------
    // Building pressure
    // -------------------------------------------------------------------------

    @SubscribeEvent
    public void onBhbHit(BhbHitEvent event) {
        if (!com.bromax.bromaxbattle.config.BromaxBattleConfig.overpower()) return;
        if (!(event.getTarget() instanceof EntityLivingBase) || !event.getTarget().isEntityAlive()) return;
        EntityLivingBase target = (EntityLivingBase) event.getTarget();
        EntityPlayer attacker = event.getAttacker();
        WeaponProfile profile = ProfileRegistry.get(event.getCategory());
        float amount = OpConfig.PLAYER_HIT_PRESSURE * levelMult(profile.overpower());
        if (event.isHeavy()) amount *= OpConfig.HEAVY_MULT;
        else if (event.isLight()) amount *= OpConfig.LIGHT_MULT;
        if (event.isCrit()) amount *= OpConfig.CRIT_MULT;
        amount *= power(attacker);
        float dealt = addPressure(target, amount, attacker);
        if (Boolean.getBoolean("bhb.debug")) {
            com.bromax.bromaxbattle.BromaxBattle.LOGGER.info("[Overpower] {} hit {}: +{} pressure (now {}), heavy={} light={} crit={}",
                    attacker.getName(), target.getName(), dealt, data(target).pressure, event.isHeavy(), event.isLight(), event.isCrit());
        }
        relieve(attacker, dealt * OpConfig.RELIEF_FRACTION);
        if (attacker instanceof EntityPlayerMP) {
            data(attacker).hudTargetId = target.getEntityId();
            OpNetwork.syncHud((EntityPlayerMP) attacker);
        }
        if (target instanceof EntityPlayerMP) OpNetwork.syncHud((EntityPlayerMP) target);
    }

    /** Mob hits on players; also opens the Glare window. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public void onIncoming(LivingAttackEvent event) {
        EntityLivingBase victim = event.getEntityLiving();
        if (victim.world.isRemote) return;
        Entity src = event.getSource().getTrueSource();

        // Staggered entities deal no damage
        if (src instanceof EntityLivingBase && ((EntityLivingBase) src).isPotionActive(OpRegistries.STAGGERED)) {
            event.setCanceled(true);
            return;
        }
        if (!(victim instanceof EntityPlayerMP) || !com.bromax.bromaxbattle.config.BromaxBattleConfig.overpower()) return;
        EntityPlayerMP player = (EntityPlayerMP) victim;

        // Forge fires this before vanilla's own immunity checks
        if (player.getHealth() <= 0f || player.isEntityInvulnerable(event.getSource()) || player.capabilities.disableDamage) return;
        if (!(src instanceof EntityLiving) || event.getSource().getImmediateSource() != src) return;
        EntityLiving mob = (EntityLiving) src;

        OverpowerData d = data(player);
        // Glare window: needs pressure already on the player before this hit
        WeaponProfile profile = ProfileRegistry.of(player.getHeldItemMainhand());
        int glare = profile != null ? profile.glare() : -2;
        float threshold = OpConfig.GLARE_THRESHOLD - 10f * glare;
        if (com.bromax.bromaxbattle.config.BromaxBattleConfig.glareStrike() && profile != null && d.pressure >= threshold && d.thrustTargetId < 0) {
            float window = OpConfig.GLARE_WINDOW_TICKS * windowMult(glare)
                    * (float) OpRegistries.value(player, OpRegistries.GLARE_WINDOW);
            d.glareTargetId = mob.getEntityId();
            d.glareWindowTicks = Math.max(1, Math.round(window));
            d.glareUntilTick = player.world.getTotalWorldTime() + d.glareWindowTicks;
            player.world.playSound(null, player.posX, player.posY, player.posZ,
                    SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 0.5f, 1.8f);
        }

        float amount = OpConfig.MOB_HIT_PRESSURE * mobClassMult(mob) * power(mob);
        float cap = isEliteOrBoss(mob) ? Float.MAX_VALUE : OpConfig.ORDINARY_MOB_CAP;
        addPressure(player, amount, mob, cap);
        d.hudTargetId = mob.getEntityId();
        OpNetwork.syncHud(player);
    }

    /** The Glare pose takes reduced damage. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public void onHurt(LivingHurtEvent event) {
        if (event.getEntityLiving() instanceof EntityPlayerMP && event.getEntityLiving().isPotionActive(OpRegistries.GLARING)) {
            event.setAmount(event.getAmount() * OpConfig.GLARE_DAMAGE_TAKEN);
        }
    }

    /** A guard stopped this hit: the blow still pushes the player's bar, by a fraction of a normal hit. */
    public static void onBlockedHit(EntityPlayerMP player, Entity attacker) {
        if (!(attacker instanceof EntityLivingBase) || !com.bromax.bromaxbattle.config.BromaxBattleConfig.overpower()) return;
        EntityLivingBase src = (EntityLivingBase) attacker;
        float amount;
        float cap = Float.MAX_VALUE;
        if (src instanceof EntityPlayer) {
            amount = OpConfig.PLAYER_HIT_PRESSURE * power(src);
        } else {
            amount = OpConfig.MOB_HIT_PRESSURE * mobClassMult(src) * power(src);
            if (!isEliteOrBoss(src)) cap = OpConfig.ORDINARY_MOB_CAP;
        }
        addPressure(player, amount * OpConfig.GUARD_BLOCKED_PRESSURE, src, cap);
        data(player).hudTargetId = src.getEntityId();
        OpNetwork.syncHud(player);
    }

    // -------------------------------------------------------------------------
    // Glare Strike
    // -------------------------------------------------------------------------

    /** Highest priority so a Glare Strike replaces BHB's normal attack (cancelled events skip BHB). */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onAttack(AttackEntityEvent event) {
        if (!(event.getEntityPlayer() instanceof EntityPlayerMP)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.getEntityPlayer();
        if (!(event.getTarget() instanceof EntityLivingBase)) return;
        if (tryGlare(player, (EntityLivingBase) event.getTarget(), player.world.getTotalWorldTime())) {
            event.setCanceled(true);
            // BHB's attack handler never sees this click, so drop the variant the client sent for it
            CombatHandler.INSTANCE.clearChosenVariant(player.getUniqueID());
        }
    }

    /** Starts a Glare Strike if this player's window is open against this target. */
    public static boolean tryGlare(EntityPlayerMP player, EntityLivingBase target, long now) {
        OverpowerData d = data(player);
        if (!com.bromax.bromaxbattle.config.BromaxBattleConfig.glareStrike() || d.glareTargetId != target.getEntityId() || now > d.glareUntilTick) return false;
        d.glareTargetId = -1;
        startGlare(player, target, now);
        return true;
    }

    private static void startGlare(EntityPlayerMP player, EntityLivingBase target, long now) {
        OverpowerData d = data(player);
        int pose = OpConfig.GLARE_POSE_TICKS;
        GuardHandler.lower(player, 0);
        target.addPotionEffect(new PotionEffect(OpRegistries.STAGGERED, OpConfig.GLARE_STAGGER_TICKS, 0, false, false));
        if (target instanceof EntityLiving) ((EntityLiving) target).getNavigator().clearPath();
        player.addPotionEffect(new PotionEffect(OpRegistries.GLARING, pose + 4, 0, false, false));
        d.thrustTargetId = target.getEntityId();
        d.thrustAtTick = now + pose;
        WorldServer level = player.getServerWorld();
        level.playSound(null, player.posX, player.posY, player.posZ, SoundEvents.EVOCATION_ILLAGER_CAST_SPELL, SoundCategory.PLAYERS, 1f, 1.4f);
        level.spawnParticle(EnumParticleTypes.CRIT_MAGIC, target.posX, target.posY + target.height * 0.6, target.posZ, 12, 0.3, 0.3, 0.3, 0.1);
        OpNetwork.playGlare(player, pose);
        OpNetwork.syncHud(player);
    }

    private void fireThrust(EntityPlayerMP player, OverpowerData d) {
        Entity e = player.world.getEntityByID(d.thrustTargetId);
        d.thrustTargetId = -1;
        if (!(e instanceof EntityLivingBase) || !e.isEntityAlive() || player.getDistanceSq(e) > 36) return;
        EntityLivingBase target = (EntityLivingBase) e;
        float damage = OpConfig.GLARE_DAMAGE * (float) OpRegistries.value(player, OpRegistries.GLARE_DAMAGE);
        target.hurtResistantTime = 0;
        target.attackEntityFrom(net.minecraft.util.DamageSource.causePlayerDamage(player), damage);
        double yaw = Math.toRadians(player.rotationYaw);
        target.knockBack(player, 0.6f, Math.sin(yaw), -Math.cos(yaw));
        // Flip the bar
        d.pressure = 0f;
        addPressure(target, OpConfig.GLARE_FLIP_PRESSURE, player);
        WorldServer level = player.getServerWorld();
        level.playSound(null, target.posX, target.posY, target.posZ, SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, SoundCategory.PLAYERS, 1f, 0.8f);
        level.spawnParticle(EnumParticleTypes.CRIT, target.posX, target.posY + target.height * 0.6, target.posZ, 16, 0.3, 0.3, 0.3, 0.3);
        d.hudTargetId = target.getEntityId();
        OpNetwork.syncHud(player);
    }

    // -------------------------------------------------------------------------
    // Decay, thrust timing, HUD refresh
    // -------------------------------------------------------------------------

    @SubscribeEvent
    public void onEntityTick(LivingEvent.LivingUpdateEvent event) {
        EntityLivingBase living = event.getEntityLiving();
        if (living.world.isRemote || !OpRegistries.hasData(living)) return;
        OverpowerData d = OpRegistries.data(living);
        long now = living.world.getTotalWorldTime();

        if (living instanceof EntityPlayerMP) {
            EntityPlayerMP player = (EntityPlayerMP) living;
            if (d.thrustTargetId >= 0 && now >= d.thrustAtTick) fireThrust(player, d);
            if (d.glareTargetId >= 0 && now > d.glareUntilTick) {
                d.glareTargetId = -1;
                OpNetwork.refreshHud(player);
            }
        }
        if (d.pressure > 0f) {
            // Steady drain, always on
            d.pressure = Math.max(0f, d.pressure - OpConfig.STEADY_DRAIN_PER_SECOND / 20f);
        }
        if (d.pressure > 0f && now - d.lastPressureTick > OpConfig.DECAY_DELAY_TICKS) {
            float rate = living instanceof EntityPlayer ? OpConfig.PLAYER_DECAY_PER_TICK : OpConfig.MOB_DECAY_PER_TICK;
            d.pressure = Math.max(0f, d.pressure - rate);
        }
        // Players see their own bar and their target's while either is non-zero
        if (living instanceof EntityPlayerMP && now - d.lastSyncTick >= 5) {
            EntityPlayerMP player = (EntityPlayerMP) living;
            Entity t = d.hudTargetId >= 0 ? player.world.getEntityByID(d.hudTargetId) : null;
            float tp = t instanceof EntityLivingBase && OpRegistries.hasData(t) ? OpRegistries.data(t).pressure : 0f;
            if (d.pressure > 0f || tp > 0f || d.glareTargetId >= 0) OpNetwork.refreshHud(player);
        }
    }

    // -------------------------------------------------------------------------

    /** Adds pressure (scaled by the target's resistance), breaking the bar at 100. Returns the amount added. */
    public static float addPressure(EntityLivingBase target, float amount, Entity by) {
        return addPressure(target, amount, by, Float.MAX_VALUE);
    }

    private static float addPressure(EntityLivingBase target, float amount, Entity by, float cap) {
        OverpowerData d = data(target);
        float resist = (float) Math.max(0.1, OpRegistries.value(target, OpRegistries.OVERPOWER_RESISTANCE));
        float add = amount / resist;
        if (isBoss(target)) add *= OpConfig.BOSS_RESISTANCE;
        float before = d.pressure;
        d.pressure = Math.min(Math.max(before, cap), before + add);
        d.pressure = Math.min(d.pressure, 100f);
        d.lastPressureTick = target.world.getTotalWorldTime();
        if (d.pressure >= 100f) breakBar(target, by);
        return Math.max(0f, d.pressure - before);
    }

    private static void relieve(EntityLivingBase entity, float amount) {
        if (!OpRegistries.hasData(entity) || amount <= 0f) return;
        OverpowerData d = OpRegistries.data(entity);
        d.pressure = Math.max(0f, d.pressure - amount);
    }

    private static void breakBar(EntityLivingBase victim, Entity by) {
        OverpowerData d = data(victim);
        d.pressure = 0f;
        int ticks = OpConfig.OVERPOWERED_TICKS;
        if (isBoss(victim)) {
            victim.addPotionEffect(new PotionEffect(OpRegistries.EXPOSED, ticks, 0, false, false));
            victim.addPotionEffect(new PotionEffect(OpRegistries.STAGGERED, OpConfig.BOSS_STAGGER_TICKS, 0, false, false));
        } else {
            victim.addPotionEffect(new PotionEffect(OpRegistries.OVERPOWERED, ticks, 0, false, false));
        }
        if (by != null) {
            double dx = by.posX - victim.posX, dz = by.posZ - victim.posZ;
            victim.knockBack(by, OpConfig.BREAK_KNOCKBACK, dx, dz);
        }
        if (victim.world instanceof WorldServer) {
            WorldServer level = (WorldServer) victim.world;
            level.playSound(null, victim.posX, victim.posY, victim.posZ, SoundEvents.ITEM_SHIELD_BREAK, SoundCategory.HOSTILE, 1f, 0.7f);
            level.spawnParticle(EnumParticleTypes.DAMAGE_INDICATOR, victim.posX, victim.posY + victim.height * 0.8, victim.posZ, 8, 0.3, 0.2, 0.3, 0.1);
        }
    }

    public static OverpowerData data(EntityLivingBase entity) {
        return OpRegistries.data(entity);
    }

    private static float power(EntityLivingBase entity) {
        return (float) OpRegistries.value(entity, OpRegistries.OVERPOWER_POWER);
    }

    /** -2..+2 -> x0.5 .. x1.5 */
    static float levelMult(int level) {
        return 1f + 0.25f * level;
    }

    /** -2..+2 -> x0.5 .. x1.75 */
    static float windowMult(int level) {
        switch (level) {
            case -2: return 0.5f;
            case -1: return 0.75f;
            case 1:  return 1.35f;
            case 2:  return 1.75f;
            default: return 1f;
        }
    }

    private static float mobClassMult(EntityLivingBase mob) {
        if (isBoss(mob)) return OpConfig.BOSS_MULT;
        if (isElite(mob)) return OpConfig.ELITE_MULT;
        return 1f;
    }

    public static boolean isBoss(EntityLivingBase e) {
        return !e.isNonBoss();
    }

    public static boolean isElite(EntityLivingBase e) {
        if (e.getMaxHealth() >= OpConfig.ELITE_HEALTH) return true;
        ResourceLocation id = EntityList.getKey(e);
        return id != null && Arrays.asList(OpConfig.ELITES).contains(id.toString());
    }

    private static boolean isEliteOrBoss(EntityLivingBase e) {
        return isBoss(e) || isElite(e);
    }
}
