package com.bromax.bromaxbattle.combat;

import com.bromax.bromaxbattle.BromaxBattle;
import com.bromax.bromaxlib.animation.AnimationController;
import com.bromax.bromaxlib.animation.AnimationDefinition;
import com.bromax.bromaxlib.animation.AnimationRegistry;
import com.bromax.bromaxbattle.weapon.AttackDefinition;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.bromax.bromaxbattle.weapon.WeaponCategory;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import net.minecraft.world.WorldServer;
import net.minecraft.util.DamageSource;
import net.minecraft.potion.PotionEffect;
import net.minecraft.init.MobEffects;
import net.minecraft.entity.Entity;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;

import net.minecraft.item.Item;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemStack;

import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.*;
import net.minecraftforge.common.MinecraftForge;
import java.util.concurrent.ConcurrentHashMap;

public class CombatHandler {

    public static CombatHandler INSTANCE;

    private final Map<UUID, Long>  attackReadyAtTick = new ConcurrentHashMap<>();
    private final Map<UUID, Long>  lastCombatHitTick = new ConcurrentHashMap<>();
    private final Map<UUID, Float> pendingDamageMult = new ConcurrentHashMap<>();
    private final Map<UUID, Float> pendingFlatBonus  = new ConcurrentHashMap<>();

    private static final long  COMBAT_WINDOW_TICKS   = 160L;
    private static final float COMBAT_HEAL_MULT      = 0.8f;
    private static final float DUAL_WIELD_DMG_MULT   = 0.8f;
    private static final float TWO_HANDED_FOCUS_MULT = 1.15f;

    // Speed damage bonus — thresholds in blocks/tick, smoothed by SpeedTracker.
    // Vanilla reference: sprint = 0.281 b/t, sprint-jump ≈ 0.356 b/t.
    private static final float SPEED_TIER_1 = 0.26f; // sprint          → +5%
    private static final float SPEED_TIER_2 = 0.33f; // sprint-jump     → +10%
    private static final float SPEED_TIER_3 = 0.42f; // beyond vanilla  → +15%

    private static final class PendingHit {
        final EntityPlayer   attacker;
        final Entity   primaryTarget;
        final float    combinedMult;
        final float    flatBonus;
        final float    aoeDamage;
        final WeaponCategory category;
        final long     fireAtTick;
        final boolean  wasCrit;
        final AttackDefinition variant;

        PendingHit(EntityPlayer attacker, Entity primaryTarget,
                   float combinedMult, float flatBonus, float aoeDamage,
                   WeaponCategory category, long fireAtTick, boolean wasCrit, AttackDefinition variant) {
            this.variant        = variant;
            this.attacker       = attacker;
            this.primaryTarget  = primaryTarget;
            this.combinedMult   = combinedMult;
            this.flatBonus      = flatBonus;
            this.aoeDamage      = aoeDamage;
            this.category       = category;
            this.fireAtTick     = fireAtTick;
            this.wasCrit        = wasCrit;
        }
    }

    private static final class PendingOffhandHit {
        final EntityPlayer   attacker;
        final Entity   target;
        final float    damage;
        final float    aoeDamage;
        final WeaponCategory category;
        final long     fireAtTick;
        final boolean  wasCrit;

        PendingOffhandHit(EntityPlayer attacker, Entity target,
                          float damage, float aoeDamage,
                          WeaponCategory category, long fireAtTick, boolean wasCrit) {
            this.attacker   = attacker;
            this.target     = target;
            this.damage     = damage;
            this.aoeDamage  = aoeDamage;
            this.category   = category;
            this.fireAtTick = fireAtTick;
            this.wasCrit    = wasCrit;
        }
    }

    private final Map<UUID, PendingHit>        pendingHits        = new ConcurrentHashMap<>();
    private final Map<UUID, PendingOffhandHit> pendingOffhandHits = new ConcurrentHashMap<>();
    private final Set<UUID>                    pendingHitRefiring = ConcurrentHashMap.newKeySet();

    private final Map<UUID, Boolean> clientOffhandTurn = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> serverOffhandTurn = new ConcurrentHashMap<>();

    // -------------------------------------------------------------------------

    // The client-side attack animation is started by BROMAX's Lib's attack hook (before the
    // attack packet goes out) -> clientAttack(), which also tells the server the chosen variant.

    /** Variant the client chose for its next attack (sent just before the attack packet). */
    private final Map<UUID, Integer> chosenVariant = new ConcurrentHashMap<>();
    private final Random clientRandom = new Random();

    /** Game tick at which this player may attack again (0 if unlocked). */
    public long attackReadyAt(UUID playerId) {
        Long t = attackReadyAtTick.get(playerId);
        return t == null ? 0L : t;
    }

    /** Blocks normal attacks until {@code tick} (a special attack is running). */
    public void lockAttacksUntil(UUID playerId, long tick) {
        attackReadyAtTick.merge(playerId, tick, Math::max);
    }

    public void setChosenVariant(UUID playerId, int idx) {
        chosenVariant.put(playerId, idx);
    }

    public void clearChosenVariant(UUID playerId) {
        chosenVariant.remove(playerId);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onAttackEntityServer(AttackEntityEvent event) {
        EntityPlayer player = event.getEntityPlayer();
        if (player.world.isRemote) return;
        if (player.isDead) return;
        if (event.getTarget() == null) return;

        UUID pid = player.getUniqueID();
        if (pendingHitRefiring.contains(pid)) return;
        Integer chosen = chosenVariant.remove(pid);

        // Anything BHB doesn't recognise attacks exactly as in vanilla: no lock, delay or pressure
        if (WeaponRegistry.INSTANCE.getAttributes(player.getHeldItemMainhand()) == null) {
            PendingHit unfired = pendingHits.remove(pid);
            if (unfired != null) firePendingHit(unfired);
            if (player instanceof net.minecraft.entity.player.EntityPlayerMP)
                GuardHandler.lower((net.minecraft.entity.player.EntityPlayerMP) player, 0);
            return;
        }

        long now    = player.world.getTotalWorldTime();
        Long readyAt = attackReadyAtTick.get(pid);
        if (readyAt != null && now < readyAt) {
            event.setCanceled(true);
            return;
        }

        // Attacking lowers the guard
        if (player instanceof net.minecraft.entity.player.EntityPlayerMP)
            GuardHandler.lower((net.minecraft.entity.player.EntityPlayerMP) player, 0);

        try {
            // A new attack must not silently overwrite an unfired pending hit —
            // long-delay heavies outlast the attack lock, and losing them drops
            // both their damage and their crits. Fire the stale hit now instead.
            PendingHit stale = pendingHits.remove(pid);
            if (stale != null) firePendingHit(stale);
            PendingOffhandHit staleOff = pendingOffhandHits.remove(pid);
            if (staleOff != null) fireOffhandHit(staleOff);

            attackReadyAtTick.put(pid, now + calcLockTicks(player, 1f));

            if (isDualWielding(player)) {
                boolean wasOffhand = serverOffhandTurn.getOrDefault(pid, false);
                serverOffhandTurn.put(pid, !wasOffhand);

                if (wasOffhand) {
                    event.setCanceled(true);
                    try {
                        ItemStack offStack = player.getItemStackFromSlot(EntityEquipmentSlot.OFFHAND);
                        WeaponAttributes offAttrs = WeaponRegistry.INSTANCE.getAttributes(offStack);
                        float offVariantMult  = 1.0f;
                        int   offHitDelay     = 0;
                        WeaponCategory offCat = null;
                        if (offAttrs != null && !offAttrs.attacks.isEmpty()) {
                            int offIdx = ComboTracker.INSTANCE.pickAttack(
                                    pid, offAttrs, player.ticksExisted + 1);
                            AttackDefinition offVariant = offAttrs.attacks.get(offIdx);
                            offVariantMult = offVariant.damageMultiplier;
                            offHitDelay    = hitDelayFor(player, offVariant);
                            offCat         = offAttrs.category;
                        }
                        // Offhand attacks roll the same 15% crit as main hand
                        boolean offCrit = player.getRNG().nextFloat() < 0.15f;
                        float offBase   = calcOffhandBaseDamage(player, offStack);
                        float offDamage = (offBase + getEnchantBonus(player, offStack, event.getTarget(), offBase))
                                          * offVariantMult * DUAL_WIELD_DMG_MULT
                                          * (offCrit ? 1.5f : 1.0f)
                                          + calcBaseWeaponDamage(offStack) * speedBonusPct(player);
                        float offAoe    = 0f;
                        if (offCat != null && AoeCalculator.hasAoe(offCat)) {
                            offAoe = offBase * AoeCalculator.getDamageMult(player, offCat)
                                     * offVariantMult * DUAL_WIELD_DMG_MULT;
                        }
                        pendingOffhandHits.put(pid, new PendingOffhandHit(
                                player, event.getTarget(),
                                offDamage, offAoe, offCat,
                                now + Math.max(offHitDelay, 1), offCrit));
                    } catch (Exception e) {
                        BromaxBattle.LOGGER.warn("[BHB] Offhand scheduling failed: {}", e.getMessage());
                    }
                    return;
                }
            }

            WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(player.getHeldItemMainhand());
            int   idx               = 0;
            float variantDamageMult = 1.0f;
            int   hitDelay          = 0;
            AttackDefinition variant = null;
            if (attrs != null && !attrs.attacks.isEmpty()) {
                idx = chosen != null && chosen >= 0 && chosen < attrs.attacks.size() && com.bromax.bromaxbattle.config.BromaxBattleConfig.attackVariants()
                        ? chosen : ComboTracker.INSTANCE.pickAttack(pid, attrs, player.ticksExisted);
                variant = attrs.attacks.get(idx);
                variantDamageMult = variant.damageMultiplier;
                hitDelay          = hitDelayFor(player, variant);
            }

            // The swing's own speed sets the wait: a heavy locks you longer, a light frees you sooner
            attackReadyAtTick.put(pid, now + calcLockTicks(player, variant == null ? 1f : variant.speedMultiplier));

            float situationMult        = isDualWielding(player) ? DUAL_WIELD_DMG_MULT
                                       : isFocused(player)      ? TWO_HANDED_FOCUS_MULT
                                       : 1.0f;
            float variantSituationMult = variantDamageMult * situationMult;
            // 15% flat crit chance — baked into combinedMult so direct damage uses it
            boolean wasCrit    = attrs != null && player.getRNG().nextFloat() < 0.15f;
            float combinedMult = wasCrit ? variantSituationMult * 1.5f : variantSituationMult;

            // Speed damage bonus — flat add from base weapon damage, deliberately
            // outside combinedMult so variant/crit multipliers don't scale it
            float speedBonus = attrs != null
                             ? calcBaseWeaponDamage(player.getHeldItemMainhand()) * speedBonusPct(player)
                             : 0f;

            if (hitDelay > 0) {
                event.setCanceled(true);
                float aoeDamage = 0f;
                if (attrs != null && AoeCalculator.hasAoe(attrs.category)) {
                    IAttributeInstance dmgAttr = player.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE);
                    if (dmgAttr != null) {
                        // AOE targets don't receive the crit multiplier
                        aoeDamage = (float) dmgAttr.getAttributeValue()
                                * AoeCalculator.getDamageMult(player, attrs.category)
                                * variantSituationMult;
                    }
                }
                pendingHits.put(pid, new PendingHit(
                        player, event.getTarget(),
                        combinedMult, speedBonus, aoeDamage,
                        attrs != null ? attrs.category : null,
                        now + hitDelay, wasCrit, variant));
            } else {
                MinecraftForge.EVENT_BUS.post(new com.bromax.bromaxbattle.api.BhbHitEvent(
                        player, event.getTarget(), variant, attrs != null ? attrs.category : null, wasCrit));
                if (combinedMult != 1.0f) pendingDamageMult.put(pid, combinedMult);
                if (speedBonus > 0f)      pendingFlatBonus.put(pid, speedBonus);
                if (attrs != null && AoeCalculator.hasAoe(attrs.category)) {
                    IAttributeInstance dmgAttr = player.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE);
                    if (dmgAttr != null) {
                        float aoeDamage = (float) dmgAttr.getAttributeValue()
                                * AoeCalculator.getDamageMult(player, attrs.category)
                                * variantSituationMult;
                        if (aoeDamage > 0) {
                            List<EntityLivingBase> aoeTargets = AoeCalculator.getTargets(
                                    player, event.getTarget(), attrs.category);
                            for (EntityLivingBase t : aoeTargets) {
                                t.attackEntityFrom(DamageSource.causePlayerDamage(player), aoeDamage);
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            BromaxBattle.LOGGER.warn("[BHB] Attack processing failed: {}", e.getMessage());
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        com.bromax.bromaxbattle.overpower.dualwield.DualWield.tick(
                net.minecraftforge.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance());

        if (com.bromax.bromaxbattle.config.BromaxBattleConfig.enableSpeedDamageBonus()) {
            for (EntityPlayer p : net.minecraftforge.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance().getPlayerList().getPlayers()) {
                SpeedTracker.tick(p);
            }
        }

        if (!pendingHits.isEmpty()) {
            Iterator<Map.Entry<UUID, PendingHit>> it = pendingHits.entrySet().iterator();
            while (it.hasNext()) {
                PendingHit hit = it.next().getValue();
                if (hit.attacker.world.getTotalWorldTime() < hit.fireAtTick) continue;
                it.remove();
                firePendingHit(hit);
            }
        }

        if (!pendingOffhandHits.isEmpty()) {
            Iterator<Map.Entry<UUID, PendingOffhandHit>> offIt = pendingOffhandHits.entrySet().iterator();
            while (offIt.hasNext()) {
                PendingOffhandHit hit = offIt.next().getValue();
                if (hit.attacker.world.getTotalWorldTime() < hit.fireAtTick) continue;
                offIt.remove();
                fireOffhandHit(hit);
            }
        }
    }

    private void firePendingHit(PendingHit hit) {
        if (hit.attacker.isDead || hit.primaryTarget.isDead) return;
        if (!(hit.attacker.world instanceof WorldServer)) return;
        WorldServer sl = (WorldServer) hit.attacker.world;

        // Direct damage — bypasses vanilla attack strength scale entirely.
        // combinedMult already includes crit (baked in at click time).
        DamageSource dmgSrc = DamageSource.causePlayerDamage(hit.attacker);
        ItemStack held      = hit.attacker.getHeldItemMainhand();
        float baseDmg      = (float) hit.attacker.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue();
        float enchantBonus = getEnchantBonus(hit.attacker, held, hit.primaryTarget, baseDmg);
        float totalDmg     = (baseDmg + enchantBonus) * hit.combinedMult + hit.flatBonus;

        // Knockback — Knockback enchantment + sprint bonus (mirrors 1.12.2 attackTargetEntityWithCurrentItem)
        if (hit.primaryTarget instanceof EntityLivingBase) {
            EntityLivingBase le = (EntityLivingBase) hit.primaryTarget;
            double kb = EnchantmentHelper.getKnockbackModifier(hit.attacker);
            if (hit.attacker.isSprinting()) kb += 1.0;
            if (kb > 0) {
                float yaw = hit.attacker.rotationYaw * (float)(Math.PI / 180.0);
                le.knockBack(hit.attacker, (float) (kb * 0.5), Math.sin(yaw), -Math.cos(yaw));
            }
        }

        clearOwnInvulnerability(hit.primaryTarget, hit.attacker);
        boolean landed = false;
        com.bromax.bromaxbattle.api.BhbApi.beginHit(new com.bromax.bromaxbattle.api.BhbHitContext(
                hit.attacker, held, hit.variant, hit.category, false));
        try {
            landed = hit.primaryTarget.attackEntityFrom(dmgSrc, totalDmg);
        } catch (Exception e) {
            BromaxBattle.LOGGER.warn("[BHB] Pending hit failed: {}", e.getMessage());
        } finally {
            com.bromax.bromaxbattle.api.BhbApi.endHit();
        }
        if (landed) {
            MinecraftForge.EVENT_BUS.post(new com.bromax.bromaxbattle.api.BhbHitEvent(
                    hit.attacker, hit.primaryTarget, hit.variant, hit.category, hit.wasCrit));
            // cancelling the vanilla attack also drops its sounds, so give the landing one back
            CombatSounds.playImpact(hit.primaryTarget, hit.category, hit.variant);
        }

        // Item on-hit behaviour + durability, as vanilla's attack does it: hitEntity runs the
        // weapon's own effects and costs the durability.
        ItemStack weapon = hit.attacker.getHeldItemMainhand();
        if (landed && !weapon.isEmpty() && hit.primaryTarget instanceof EntityLivingBase) {
            try {
                weapon.hitEntity((EntityLivingBase) hit.primaryTarget, hit.attacker);
                if (weapon.isEmpty()) hit.attacker.setHeldItem(net.minecraft.util.EnumHand.MAIN_HAND, ItemStack.EMPTY);
            } catch (Exception e) {
                BromaxBattle.LOGGER.warn("[BHB] Weapon on-hit failed: {}", e.getMessage());
            }
        }

        // Reset cooldown bar so the indicator refill plays for the next attack
        hit.attacker.resetCooldown();

        // Post-attack enchantment effects (fire aspect, etc.), only for hits that landed
        if (landed) try {
            // 1.12.2 equivalents of attackTargetEntityWithCurrentItem's enchantment follow-ups
            int fireAspect = EnchantmentHelper.getFireAspectModifier(hit.attacker);
            if (fireAspect > 0) hit.primaryTarget.setFire(fireAspect * 4);
            if (hit.primaryTarget instanceof EntityLivingBase) {
                EnchantmentHelper.applyThornEnchantments((EntityLivingBase) hit.primaryTarget, hit.attacker);
            }
            EnchantmentHelper.applyArthropodEnchantments(hit.attacker, hit.primaryTarget);
        } catch (Exception ignored) {
        }

        // Crit particles + sound — wasCrit is already baked into totalDmg
        if (hit.wasCrit && !hit.primaryTarget.isDead) {
            // crit() on ServerPlayer sends ClientboundAnimatePacket(entity, 4)
            hit.attacker.onCriticalHit(hit.primaryTarget);
            sl.playSound(null, hit.primaryTarget.posX, hit.primaryTarget.posY, hit.primaryTarget.posZ,
                    net.minecraft.init.SoundEvents.ENTITY_PLAYER_ATTACK_CRIT,
                    hit.attacker.getSoundCategory(), 1.0f, 1.0f);
        }

        if (hit.aoeDamage > 0 && hit.category != null) {
            try {
                List<EntityLivingBase> aoeTargets = AoeCalculator.getTargets(
                        hit.attacker, hit.primaryTarget, hit.category);
                for (EntityLivingBase t : aoeTargets) {
                    t.attackEntityFrom(DamageSource.causePlayerDamage(hit.attacker), hit.aoeDamage);
                }
            } catch (Exception e) {
                BromaxBattle.LOGGER.warn("[BHB] Pending AOE failed: {}", e.getMessage());
            }
        }
    }

    private void fireOffhandHit(PendingOffhandHit hit) {
        if (hit.attacker.isDead || hit.target.isDead) return;

        try {
            clearOwnInvulnerability(hit.target, hit.attacker);
            hit.target.attackEntityFrom(DamageSource.causePlayerDamage(hit.attacker), hit.damage);
        } catch (Exception e) {
            BromaxBattle.LOGGER.warn("[BHB] Offhand hit failed: {}", e.getMessage());
        }

        if (hit.wasCrit && !hit.target.isDead && hit.attacker.world instanceof WorldServer) {
            hit.attacker.onCriticalHit(hit.target);
            hit.attacker.world.playSound(null, hit.target.posX, hit.target.posY, hit.target.posZ,
                    net.minecraft.init.SoundEvents.ENTITY_PLAYER_ATTACK_CRIT,
                    hit.attacker.getSoundCategory(), 1.0f, 1.0f);
        }

        ItemStack offWeapon = hit.attacker.getItemStackFromSlot(EntityEquipmentSlot.OFFHAND);
        if (!offWeapon.isEmpty()) offWeapon.damageItem(1, hit.attacker);

        if (hit.aoeDamage > 0 && hit.category != null) {
            try {
                List<EntityLivingBase> aoeTargets = AoeCalculator.getTargets(
                        hit.attacker, hit.target, hit.category);
                for (EntityLivingBase t : aoeTargets) {
                    t.attackEntityFrom(DamageSource.causePlayerDamage(hit.attacker), hit.aoeDamage);
                }
            } catch (Exception e) {
                BromaxBattle.LOGGER.warn("[BHB] Offhand AOE failed: {}", e.getMessage());
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.NORMAL)
    public void onLivingHurt(LivingHurtEvent event) {
        if (event.getSource() == null) return;
        Entity src = event.getSource().getTrueSource();
        if (!(src instanceof EntityPlayer)) return;
        EntityPlayer attacker = (EntityPlayer) src;
        if (attacker.world.isRemote) return;
        Float mult = pendingDamageMult.remove(attacker.getUniqueID());
        Float flat = pendingFlatBonus.remove(attacker.getUniqueID());
        if (mult == null && flat == null) return;
        float amount = event.getAmount();
        if (mult != null) amount *= mult;
        if (flat != null) amount += flat;
        event.setAmount(amount);
    }

    @SubscribeEvent
    public void onPlayerHurt(LivingHurtEvent event) {
        if (!(event.getEntityLiving() instanceof EntityPlayer)) return;
        EntityPlayer player = (EntityPlayer) event.getEntityLiving();
        if (player.world.isRemote) return;
        if (event.getSource() == null) return;
        if (!(event.getSource().getTrueSource() instanceof EntityLivingBase)) return;
        lastCombatHitTick.put(player.getUniqueID(), player.world.getTotalWorldTime());
    }

    @SubscribeEvent
    public void onPlayerHeal(LivingHealEvent event) {
        if (!(event.getEntityLiving() instanceof EntityPlayer)) return;
        EntityPlayer player = (EntityPlayer) event.getEntityLiving();
        if (player.world.isRemote) return;
        Long hitTick = lastCombatHitTick.get(player.getUniqueID());
        if (hitTick == null) return;
        if (player.world.getTotalWorldTime() - hitTick > COMBAT_WINDOW_TICKS) return;
        event.setAmount(event.getAmount() * COMBAT_HEAL_MULT);
    }

    @SubscribeEvent
    public void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        EntityPlayer player = event.player;
        UUID id = player.getUniqueID();
        attackReadyAtTick.remove(id);
        com.bromax.bromaxbattle.special.Specials.forget(id);
        pendingDamageMult.remove(id);
        pendingFlatBonus.remove(id);
        lastCombatHitTick.remove(id);
        SpeedTracker.clear(id);
        pendingHits.remove(id);
        pendingOffhandHits.remove(id);
        clientOffhandTurn.remove(id);
        serverOffhandTurn.remove(id);
        chosenVariant.remove(id);
        com.bromax.bromaxbattle.overpower.dualwield.DualWield.clear(id);
    }

    @SubscribeEvent
    public void onSwingEmpty(PlayerInteractEvent.LeftClickEmpty event) {
        EntityPlayer player = event.getEntityPlayer();
        if (!player.world.isRemote) return;
        // A swing at empty air sends no attack packet, so the server would keep the guard up
        // while the swing replaces its pose
        if (BromaxBattle.proxy.isGuarding(player)) {
            com.bromax.bromaxbattle.overpower.network.OpNetwork.sendToServer(
                    new com.bromax.bromaxbattle.overpower.network.OpNetwork.GuardToggle());
        }
        triggerAnimation(player, false);
    }

    // -------------------------------------------------------------------------

    public void clientAttack(EntityPlayer player) {
        UUID pid = player.getUniqueID();
        if (isDualWielding(player)) {
            clientOffhandTurn.put(pid, !clientOffhandTurn.getOrDefault(pid, false));
        }
        int idx = triggerAnimation(player, true);
        // The server applies this variant's damage, so the hit always matches the swing shown
        if (idx >= 0) com.bromax.bromaxbattle.overpower.network.OpNetwork.sendToServer(
                new com.bromax.bromaxbattle.overpower.network.OpNetwork.AttackVariant(idx));
    }

    /** Picks this swing's variant and plays it; returns the variant index, or -1 for no BHB weapon. */
    private int triggerAnimation(EntityPlayer player, boolean dualWieldTurn) {
        int idx = -1;
        try {
            UUID pid = player.getUniqueID();
            ItemStack held = player.getHeldItemMainhand();
            WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(held);
            if (attrs == null || attrs.attacks.isEmpty()) return -1;

            idx = ComboTracker.INSTANCE.pickAttackRandom(attrs, clientRandom);
            AttackDefinition attack = attrs.attacks.get(idx);
            if (attack == null || attack.animation == null) return idx;

            // Tell the cooldown-bar indicator what variant just fired
            com.bromax.bromaxbattle.client.VariantIndicator.update(attack);

            AnimationDefinition anim = AnimationRegistry.INSTANCE.get(attack.animation);
            if (anim == null) {
                BromaxBattle.LOGGER.warn("[BHB] Animation not found: {}", attack.animation);
                return idx;
            }

            float speed = liveSpeedMultiplier(player) * attack.speedMultiplier;
            boolean offhand = dualWieldTurn && isDualWielding(player) && clientOffhandTurn.getOrDefault(pid, false);
            if (offhand) AnimationController.INSTANCE.playOffhand(pid, anim, speed);
            else AnimationController.INSTANCE.play(pid, anim, speed);
            // playerAnimator swing, swing sound, hold-to-attack timing (client only)
            BromaxBattle.proxy.playAttack(player, attrs.category, attack, offhand);
        } catch (Exception e) {
            BromaxBattle.LOGGER.warn("[BHB] triggerAnimation failed: {}", e.getMessage());
        }
        return idx;
    }

    // -------------------------------------------------------------------------

    private static boolean isDualWielding(EntityPlayer player) {
        if (!com.bromax.bromaxbattle.config.BromaxBattleConfig.offhandAttacks()) return false;
        if (com.bromax.bromaxbattle.api.BhbApi.isDualWieldHandledExternally()) return false;
        WeaponAttributes mainAttrs = WeaponRegistry.INSTANCE.getAttributes(player.getHeldItemMainhand());
        if (mainAttrs != null && mainAttrs.category.isTwoHanded()) return false;
        ItemStack offhand = player.getItemStackFromSlot(EntityEquipmentSlot.OFFHAND);
        if (offhand.isEmpty()) return false;
        Item item = offhand.getItem();
        if (item instanceof ItemSword || item instanceof ItemAxe) return true;
        if (WeaponRegistry.INSTANCE.getAttributes(offhand) != null) return true;
        return !offhand.getAttributeModifiers(EntityEquipmentSlot.MAINHAND)
                .get(SharedMonsterAttributes.ATTACK_DAMAGE.getName()).isEmpty();
    }

    private static boolean isFocused(EntityPlayer player) {
        WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(player.getHeldItemMainhand());
        if (attrs == null || !attrs.category.isTwoHanded()) return false;
        // BMM weapons get their bonus from their own Two-Handed trait; adding ours would double it
        net.minecraft.util.ResourceLocation id = player.getHeldItemMainhand().getItem().getRegistryName();
        if (id != null && "bromax_melees".equals(id.getResourceDomain())) return false;
        return player.getItemStackFromSlot(EntityEquipmentSlot.OFFHAND).isEmpty();
    }

    private static float liveSpeedMultiplier(EntityPlayer player) {
        try {
            IAttributeInstance attr = player.getEntityAttribute(SharedMonsterAttributes.ATTACK_SPEED);
            if (attr == null) return 1.0f;
            float multiplier = (float) (attr.getAttributeValue() / 1.6);
            if (!Float.isFinite(multiplier)) return 1.0f;
            return Math.max(0.4f, Math.min(2.5f, multiplier));
        } catch (Exception e) {
            return 1.0f;
        }
    }

    /**
     * Delayed hits land hit_delay ticks after the click, and the delay varies by variant, so two
     * hits paced by the attack lock can still arrive under 10 ticks apart (heavy then light).
     * Vanilla's hurt() then keeps only the damage above the previous hit, often nothing. The
     * attack lock already rate-limits BHB, so drop the i-frames this player's own last hit left;
     * damage from anyone else keeps its normal protection.
     */
    private static void clearOwnInvulnerability(Entity target, EntityPlayer attacker) {
        if (target instanceof EntityLivingBase && ((EntityLivingBase) target).getRevengeTarget() == attacker) {
            target.hurtResistantTime = 0;
        }
    }

    /**
     * Ticks one swing of {@code attack} lasts on screen: one attack lock, stretched or squeezed by the
     * variant's speed. The client fits the playerAnimator swing to it; the server times damage by it.
     */
    public static float swingTicks(EntityPlayer player, AttackDefinition attack) {
        return player.getCooldownPeriod() / Math.max(0.1f, attack.speedMultiplier);
    }

    /** Damage lands at the swing's strike pose, or after the old fixed hit_delay without one. */
    static int hitDelayFor(EntityPlayer player, AttackDefinition attack) {
        if (attack.impact > 0f) return Math.max(1, Math.round(attack.impact * swingTicks(player, attack)));
        return attack.hitDelay;
    }

    private static long calcLockTicks(EntityPlayer player, float variantSpeed) {
        try {
            IAttributeInstance attr = player.getEntityAttribute(SharedMonsterAttributes.ATTACK_SPEED);
            if (attr == null) return 12L;
            double speed = attr.getAttributeValue();
            if (!Double.isFinite(speed) || speed <= 0) return 12L;
            // Vanilla deals full damage once getAttackStrengthScale(0.5) reaches 1,
            // i.e. after ceil(period - 0.5) ticks. Plain ceil(period) was a tick
            // longer for non-integer periods (sword 1.6: 13 vs 12), costing ~8% DPS
            // and refusing clicks made on a full cooldown bar.
            // (epsilon: attribute sums like 4.0 - 2.4 land a hair under 1.6, which
            // would otherwise push 12.0 up to 13)
            long ticks = (long) Math.ceil(20.0 / speed / Math.max(0.1f, variantSpeed) - 0.5 - 1e-6);
            return Math.max(4L, Math.min(300L, ticks));
        } catch (Exception e) {
            return 12L;
        }
    }

    private static float speedBonusPct(EntityPlayer player) {
        if (!com.bromax.bromaxbattle.config.BromaxBattleConfig.enableSpeedDamageBonus()) return 0f;
        float speed = SpeedTracker.getSpeed(player.getUniqueID());
        if (speed >= SPEED_TIER_3) return 0.15f;
        if (speed >= SPEED_TIER_2) return 0.10f;
        if (speed >= SPEED_TIER_1) return 0.05f;
        return 0f;
    }

    /** The weapon's own flat attack damage (player base 1 + ADD_VALUE modifiers).
     *  Excludes Strength and multiplicative modifiers — the speed bonus scales
     *  off what the weapon is, not what buffs are running. */
    private static float calcBaseWeaponDamage(ItemStack stack) {
        return Math.max(0f, 1.0f + flatDamage(stack));
    }

    private static float calcOffhandBaseDamage(EntityPlayer player, ItemStack offhand) {
        float base = 1.0f + flatDamage(offhand);
        PotionEffect str = player.getActivePotionEffect(MobEffects.STRENGTH);
        if (str != null) base += 3.0f * (str.getAmplifier() + 1);
        return Math.max(0f, base);
    }

    /** Sum of the stack's additive (operation 0) main-hand attack damage modifiers. */
    private static float flatDamage(ItemStack stack) {
        float sum = 0f;
        for (AttributeModifier mod : stack.getAttributeModifiers(EntityEquipmentSlot.MAINHAND)
                .get(SharedMonsterAttributes.ATTACK_DAMAGE.getName())) {
            if (mod.getOperation() == 0) sum += (float) mod.getAmount();
        }
        return sum;
    }

    /** Enchantment damage bonus (1.12.2: additive, by the target's creature attribute). */
    private static float getEnchantBonus(EntityPlayer player, ItemStack stack, Entity target, float baseDamage) {
        net.minecraft.entity.EnumCreatureAttribute type = target instanceof EntityLivingBase
                ? ((EntityLivingBase) target).getCreatureAttribute() : net.minecraft.entity.EnumCreatureAttribute.UNDEFINED;
        return EnchantmentHelper.getModifierForCreature(stack, type);
    }
}
