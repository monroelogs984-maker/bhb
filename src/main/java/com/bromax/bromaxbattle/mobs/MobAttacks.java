package com.bromax.bromaxbattle.mobs;

import com.bromax.bromaxbattle.BromaxBattle;
import com.bromax.bromaxbattle.config.BromaxBattleConfig;
import com.bromax.bromaxbattle.overpower.network.OpNetwork;
import com.bromax.bromaxbattle.weapon.AttackDefinition;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Mobs holding a BHB weapon swing it with BHB's moves (features.mobAttacks). The vanilla instant
 * hit is held back: the mob starts a swing that everyone tracking it sees, and the hit lands at the
 * swing's strike if the target is still in reach. One swing at a time; attacks asked for mid-swing
 * are swallowed, since the swing's own hit is on its way.
 */
public final class MobAttacks {
    /** Mobs that get BHB moves with features.mobAttacks on (vanilla humanoids; pack makers can add to it). */
    public static final TagKey<EntityType<?>> MOVERS = TagKey.create(Registries.ENTITY_TYPE,
            new ResourceLocation(BromaxBattle.MOD_ID, "weapon_moves"));
    /** Entity types that keep vanilla attacks even with the feature on. */
    public static final TagKey<EntityType<?>> EXCLUDED = TagKey.create(Registries.ENTITY_TYPE,
            new ResourceLocation(BromaxBattle.MOD_ID, "no_weapon_moves"));

    private record Pending(LivingEntity target, long hitAt, float damage) {}

    private static final Map<Mob, Pending> PENDING = new WeakHashMap<>();
    /** The mob whose held-back hit is landing now, so the mixin lets it through. */
    private static final ThreadLocal<Mob> RELEASING = new ThreadLocal<>();
    private static float releasingDamage = 1f;

    private MobAttacks() {}

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(MobAttacks::onServerTick);
        MinecraftForge.EVENT_BUS.addListener(MobAttacks::onIncomingDamage);
    }

    /** From Mob.doHurtTarget: true means BHB has taken this attack over and vanilla's hit must not happen. */
    public static boolean intercept(Mob mob, Entity target) {
        if (mob.level().isClientSide || !BromaxBattleConfig.mobAttacks()) return false;
        if (RELEASING.get() == mob) return false;
        if (!(target instanceof LivingEntity living) || !takesPart(mob)) return false;
        ItemStack held = mob.getMainHandItem();
        WeaponAttributes attrs = movesFor(held);
        if (attrs == null) return false;
        if (PENDING.containsKey(mob)) return true;

        int idx = BromaxBattleConfig.attackVariants() ? pick(attrs, mob.getRandom()) : 0;
        AttackDefinition attack = attrs.attacks.get(idx);
        Timing t = timing(held, attack);
        PENDING.put(mob, new Pending(living, mob.level().getGameTime() + t.hit, attack.damageMultiplier));
        OpNetwork.sendToTracking(mob, new OpNetwork.MobSwing(mob.getId(), idx, t.ticks, t.hit));
        return true;
    }

    /** In the weapon_moves tag, or humanoid-shaped with features.anyHumanoidMobs on; never in no_weapon_moves. */
    public static boolean takesPart(Mob mob) {
        EntityType<?> type = mob.getType();
        if (type.is(EXCLUDED)) return false;
        if (type.is(MOVERS)) return true;
        return BromaxBattleConfig.mobAttacksAnyHumanoid() && humanoidShaped(type);
    }

    /**
     * The server can't see models, so "humanoid" goes by size: person-sized and upright
     * (1.4 to 2.4 blocks tall, at most a block wide, about twice as tall as wide).
     */
    private static boolean humanoidShaped(EntityType<?> type) {
        float w = type.getDimensions().width, h = type.getDimensions().height;
        return h >= 1.4f && h <= 2.4f && w >= 0.4f && w <= 1.0f && h >= 1.8f * w;
    }

    /**
     * The moves for what the mob holds: its BHB weapon's, or Gauntlets punches for an empty hand or
     * a non-weapon. Null (vanilla attack) for a ranged weapon. Shared with the client, which picks
     * the same set from the synced held item.
     */
    public static WeaponAttributes movesFor(ItemStack held) {
        WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(held);
        if (attrs != null && attrs.category.isRanged()) return null;
        if (attrs == null || attrs.attacks.isEmpty()) {
            attrs = WeaponRegistry.INSTANCE.getCategoryDefaults(com.bromax.bromaxbattle.weapon.WeaponCategory.GAUNTLETS);
        }
        return attrs == null || attrs.attacks.isEmpty() ? null : attrs;
    }

    public record Timing(int ticks, int hit) {}

    /**
     * How long the swing lasts and when it strikes. A player's cooldown with this weapon, over the
     * variant's speed; stretched when the strike would come sooner than minWindupTicks.
     */
    public static Timing timing(ItemStack held, AttackDefinition attack) {
        double speed = 4.0;
        for (AttributeModifier m : held.getAttributeModifiers(EquipmentSlot.MAINHAND).get(Attributes.ATTACK_SPEED)) {
            if (m.getOperation() == AttributeModifier.Operation.ADDITION) speed += m.getAmount();
        }
        float cooldown = (float) (20.0 / Math.max(0.5, speed));
        float ticks = cooldown / Math.max(0.1f, attack.speedMultiplier);
        float share = attack.impact > 0f ? attack.impact : Math.min(0.9f, attack.hitDelay / Math.max(1f, cooldown));
        if (share <= 0f) share = 0.4f;
        int min = BromaxBattleConfig.mobMinWindup();
        if (share * ticks < min) ticks = min / share;
        int total = Math.max(2, Math.round(ticks));
        return new Timing(total, Math.max(1, Math.round(share * total)));
    }

    private static int pick(WeaponAttributes attrs, RandomSource random) {
        int roll = random.nextInt(attrs.totalWeight);
        for (int i = 0; i < attrs.attacks.size(); i++) {
            roll -= attrs.attacks.get(i).weight;
            if (roll < 0) return i;
        }
        return 0;
    }

    private static void onServerTick(net.minecraftforge.event.TickEvent.ServerTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        if (PENDING.isEmpty()) return;
        List<Map.Entry<Mob, Pending>> due = new ArrayList<>();
        for (Iterator<Map.Entry<Mob, Pending>> it = PENDING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Mob, Pending> e = it.next();
            Mob mob = e.getKey();
            if (mob == null || mob.isRemoved() || !mob.isAlive()) { it.remove(); continue; }
            if (mob.level().getGameTime() >= e.getValue().hitAt()) { due.add(e); it.remove(); }
        }
        for (Map.Entry<Mob, Pending> e : due) release(e.getKey(), e.getValue());
    }

    private static void release(Mob mob, Pending p) {
        LivingEntity target = p.target();
        if (!target.isAlive() || target.isRemoved() || target.level() != mob.level()) return;
        if (!inReach(mob, target)) return; // stepped out of reach: a miss
        RELEASING.set(mob);
        releasingDamage = p.damage();
        try {
            mob.doHurtTarget(target);
        } finally {
            RELEASING.remove();
            releasingDamage = 1f;
        }
    }

    /** 1.20.1's MeleeAttackGoal reach: (2 x mob width)^2 + target width, against the squared distance. */
    private static boolean inReach(Mob mob, LivingEntity target) {
        double reach = mob.getBbWidth() * 2.0 * mob.getBbWidth() * 2.0 + target.getBbWidth();
        return mob.distanceToSqr(target.getX(), target.getY(), target.getZ()) <= reach;
    }

    private static void onIncomingDamage(LivingHurtEvent event) {
        Mob mob = RELEASING.get();
        if (mob != null && event.getSource().getEntity() == mob && releasingDamage != 1f) {
            event.setAmount(event.getAmount() * releasingDamage);
        }
    }

    /** Test hook: whether the mob is mid-swing. */
    public static boolean isSwinging(Mob mob) {
        return PENDING.containsKey(mob);
    }
}
