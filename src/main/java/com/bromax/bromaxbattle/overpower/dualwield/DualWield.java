package com.bromax.bromaxbattle.overpower.dualwield;

import com.bromax.bromaxbattle.api.BhbHitEvent;
import com.bromax.bromaxbattle.weapon.AttackDefinition;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import com.bromax.bromaxbattle.overpower.combat.OverpowerManager;
import com.bromax.bromaxbattle.overpower.config.OpConfig;
import com.bromax.bromaxbattle.overpower.network.OpNetwork;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraftforge.common.MinecraftForge;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Off-hand attacks, after Offhand Combat: with a BHB weapon in the off hand, right-click attacks
 * with it on its own cooldown (main-hand attacks keep theirs). The off-hand hit uses the off-hand
 * weapon's own damage, enchantments, durability and Overpower profile. Not available while the
 * main hand holds a two-handed weapon.
 */
public final class DualWield {
    private DualWield() {}

    private static final Map<UUID, Long> READY_AT = new ConcurrentHashMap<>();
    /** Set while an off-hand hit is being applied, so the damage trade-off reads the off-hand profile. */
    public static final ThreadLocal<Boolean> OFFHAND_HIT = ThreadLocal.withInitial(() -> false);

    /**
     * Whether this player can attack with the off hand at all (client and server): any BHB weapon
     * in the off hand, alongside anything in the main hand. A two-handed main weapon only gives up
     * its empty-off-hand damage bonus.
     */
    public static boolean canDualWield(Player player) {
        if (!com.bromax.bromaxbattle.config.BromaxBattleConfig.offhandAttacks()) return false;
        ItemStack off = player.getOffhandItem();
        if (off.isEmpty() || off.getItem() instanceof ShieldItem) return false;
        return WeaponRegistry.INSTANCE.getAttributes(off) != null;
    }

    /** The off-hand wait for a particular swing: its speed stretches or shortens the weapon's own. */
    public static int lockTicks(ItemStack off, AttackDefinition attack) {
        float speed = attack == null ? 1f : Math.max(0.1f, attack.speedMultiplier);
        return Math.max(4, Math.round(lockTicks(off) / speed));
    }

    /** Ticks between off-hand attacks: the vanilla full-charge time for the off-hand weapon's speed. */
    public static int lockTicks(ItemStack off) {
        double speed = 4.0;
        double[] mult = {0};
        double[] add = {0};
        for (AttributeModifier mod : off.getAttributeModifiers(EquipmentSlot.MAINHAND).get(Attributes.ATTACK_SPEED)) {
            if (mod.getOperation() == AttributeModifier.Operation.ADDITION) add[0] += mod.getAmount();
            else mult[0] += mod.getAmount();
        }
        speed = (speed + add[0]) * (1 + mult[0]);
        if (speed <= 0) return 20;
        return (int) Math.max(4, Math.ceil(20.0 / speed - 0.5 - 1e-6));
    }

    public static void handle(ServerPlayer player, int targetId, int variant) {
        if (!canDualWield(player) || player.isSpectator()) return;
        long now = player.level().getGameTime();
        Long ready = READY_AT.get(player.getUUID());
        if (ready != null && now < ready) return;
        ItemStack off = player.getOffhandItem();
        com.bromax.bromaxbattle.combat.GuardHandler.lower(player, 0);
        WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(off);
        // The client picked the variant and is already animating it; the hit matches it
        int idx = variant >= 0 && variant < attrs.attacks.size() ? variant : 0;
        int swing = lockTicks(off, attrs.attacks.isEmpty() ? null : attrs.attacks.get(idx));
        READY_AT.put(player.getUUID(), now + swing);
        OpNetwork.offhandSwing(player, idx);
        player.swing(net.minecraft.world.InteractionHand.OFF_HAND, false);

        Entity e = targetId >= 0 ? player.level().getEntity(targetId) : null;
        if (!(e instanceof LivingEntity target) || !target.isAlive() || target == player) return;
        if (!player.canReach(target, 1.0)) return;

        // A Glare Strike can be thrown with either hand
        if (OverpowerManager.tryGlare(player, target, now)) return;

        AttackDefinition attack = attrs.attacks.isEmpty() ? null : attrs.attacks.get(idx);
        // Damage lands when the mirrored swing, one off-hand cooldown long, reaches its strike
        long delay = attack == null ? 0 : Math.round(attack.impact * swing);
        PENDING.put(player.getUUID(), new Pending(targetId, idx, off.getItem(), now + delay));
    }

    private record Pending(int targetId, int variant, net.minecraft.world.item.Item weapon, long at) {}

    private static final Map<UUID, Pending> PENDING = new ConcurrentHashMap<>();

    /** Lands off-hand hits that have reached their strike. */
    public static void tick(net.minecraft.server.MinecraftServer server) {
        if (PENDING.isEmpty()) return;
        for (var it = PENDING.entrySet().iterator(); it.hasNext();) {
            var e = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
            if (player == null) { it.remove(); continue; }
            if (player.level().getGameTime() < e.getValue().at()) continue;
            it.remove();
            land(player, e.getValue());
        }
    }

    private static void land(ServerPlayer player, Pending hit) {
        ItemStack off = player.getOffhandItem();
        if (!player.isAlive() || !off.is(hit.weapon()) || !canDualWield(player)) return;
        if (!(player.level().getEntity(hit.targetId()) instanceof LivingEntity target) || !target.isAlive()) return;
        // a little slack: the target may have stepped back during the swing
        if (!player.canReach(target, 1.5)) return;
        WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(off);
        AttackDefinition attack = hit.variant() < attrs.attacks.size() ? attrs.attacks.get(hit.variant()) : null;
        DamageSource src = player.damageSources().playerAttack(player);
        float base = offhandBaseDamage(player, off);
        boolean crit = player.getRandom().nextFloat() < 0.15f;
        if (target.getLastHurtByMob() == player) target.invulnerableTime = 0;

        // Swap the hands for the duration of the hit. Enchantment effects, weapon traits and
        // other mods' damage listeners all read the MAIN hand, so without this an off-hand hit
        // fired the main weapon's Fire Aspect, BMM traits, etc. Both slots are restored before
        // the tick ends, so no equipment change is detected (no attribute churn, no sounds).
        var inv = player.getInventory();
        int sel = inv.selected;
        ItemStack mainStack = inv.items.get(sel);
        inv.items.set(sel, off);
        inv.offhand.set(0, mainStack);
        boolean landed = false;
        OFFHAND_HIT.set(true);
        com.bromax.bromaxbattle.api.BhbApi.beginHit(new com.bromax.bromaxbattle.api.BhbHitContext(
                player, off, attack, attrs.category, true));
        try {
            float enchant = EnchantmentHelper.getDamageBonus(off, target.getMobType());
            float damage = (base + enchant) * (attack != null ? attack.damageMultiplier : 1f)
                    * (crit ? 1.5f : 1f) * OpConfig.f(OpConfig.OFFHAND_DAMAGE);
            // With the hands swapped, these read the off-hand weapon's enchantments
            int fire = EnchantmentHelper.getFireAspect(player);
            int knockback = EnchantmentHelper.getKnockbackBonus(player);
            landed = target.hurt(src, damage);
            if (landed) {
                double yaw = Math.toRadians(player.getYRot());
                target.knockback(0.25 + knockback * 0.5, Math.sin(yaw), -Math.cos(yaw));
                if (fire > 0) target.setSecondsOnFire(fire * 4);
                off.hurtEnemy(target, player);
                EnchantmentHelper.doPostHurtEffects(target, player);
                EnchantmentHelper.doPostDamageEffects(player, target);
            }
        } catch (Exception ex) {
            com.bromax.bromaxbattle.BromaxBattle.LOGGER.warn("[BHB] Off-hand hit failed: {}", ex.getMessage());
        } finally {
            com.bromax.bromaxbattle.api.BhbApi.endHit();
            OFFHAND_HIT.set(false);
            // The off-hand weapon may have broken (postHurtEnemy empties the stack in place)
            ItemStack offAfter = inv.items.get(sel);
            inv.items.set(sel, mainStack);
            inv.offhand.set(0, offAfter);
        }
        if (!landed) return;
        if (crit) player.crit(target);
        com.bromax.bromaxbattle.combat.CombatSounds.playImpact(target, attrs.category, attack);
        if (crit) player.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1f, 1.1f);
        MinecraftForge.EVENT_BUS.post(new BhbHitEvent(player, target, attack, attrs.category, crit));
    }

    /** Player base 1 + the off-hand weapon's flat damage + Strength (as the main hand would get). */
    private static float offhandBaseDamage(Player player, ItemStack off) {
        float base = 1.0f;
        for (AttributeModifier mod : off.getAttributeModifiers(EquipmentSlot.MAINHAND).get(Attributes.ATTACK_DAMAGE)) {
            if (mod.getOperation() == AttributeModifier.Operation.ADDITION) base += (float) mod.getAmount();
        }
        var str = player.getEffect(MobEffects.DAMAGE_BOOST);
        if (str != null) base += 3.0f * (str.getAmplifier() + 1);
        return Math.max(0f, base);
    }

    public static void clear(UUID id) {
        READY_AT.remove(id);
        PENDING.remove(id);
    }
}
