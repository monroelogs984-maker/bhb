package com.bromax.bromaxbattle.mobs;

import com.bromax.bromaxbattle.config.BromaxBattleConfig;
import com.bromax.bromaxbattle.overpower.network.OpNetwork;
import com.bromax.bromaxbattle.weapon.AttackDefinition;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.bromax.bromaxbattle.weapon.WeaponCategory;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Mob weapon moves (features.mobAttacks). A mob's melee hit is held back when it starts: the mob
 * swings with BHB's moves for what it holds, and the hit lands at the swing's strike, if the target
 * is still in reach. 1.12.2 has no hook in the mob's attack itself, so the start is the moment the
 * vanilla hit reaches the target (LivingAttackEvent), which is cancelled and replayed later.
 */
public final class MobAttacks {
    /** Mobs that get BHB moves with features.mobAttacks on (vanilla humanoids; mobs.weaponMoves in the config). */
    public static final String[] DEFAULT_MOVERS = {
        "minecraft:zombie", "minecraft:husk", "minecraft:zombie_villager", "minecraft:zombie_pigman",
        "minecraft:skeleton", "minecraft:stray", "minecraft:wither_skeleton",
        "minecraft:vindication_illager", "minecraft:illusion_illager",
    };

    private static final Set<ResourceLocation> MOVERS = new HashSet<>();
    private static final Set<ResourceLocation> EXCLUDED = new HashSet<>();

    private static final class Pending {
        final EntityLivingBase target; final long hitAt; final float damage;
        Pending(EntityLivingBase target, long hitAt, float damage) { this.target = target; this.hitAt = hitAt; this.damage = damage; }
    }

    private static final Map<EntityLiving, Pending> PENDING = new WeakHashMap<>();
    /** The mob whose held-back hit is landing now, so it is let through. */
    private static final ThreadLocal<EntityLiving> RELEASING = new ThreadLocal<>();
    private static float releasingDamage = 1f;

    private MobAttacks() {}

    public static void setLists(String[] movers, String[] excluded) {
        MOVERS.clear();
        EXCLUDED.clear();
        for (String s : movers) MOVERS.add(new ResourceLocation(s.trim()));
        for (String s : excluded) EXCLUDED.add(new ResourceLocation(s.trim()));
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.register(new MobAttacks());
    }

    /** A mob's own melee hit (not thorns, projectiles or anything else it caused). */
    private static EntityLiving meleeAttacker(DamageSource source) {
        if (!"mob".equals(source.getDamageType()) || source.isProjectile()) return null;
        if (!(source.getTrueSource() instanceof EntityLiving) || source.getImmediateSource() != source.getTrueSource()) return null;
        return (EntityLiving) source.getTrueSource();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onAttack(LivingAttackEvent event) {
        EntityLiving mob = meleeAttacker(event.getSource());
        if (mob != null && intercept(mob, event.getEntityLiving())) event.setCanceled(true);
    }

    /** True means BHB has taken this attack over and vanilla's hit must not happen now. */
    public static boolean intercept(EntityLiving mob, EntityLivingBase target) {
        if (mob.world.isRemote || !BromaxBattleConfig.mobAttacks()) return false;
        if (RELEASING.get() == mob) return false;
        if (!takesPart(mob)) return false;
        ItemStack held = mob.getHeldItemMainhand();
        WeaponAttributes attrs = movesFor(held);
        if (attrs == null) return false;
        if (PENDING.containsKey(mob)) return true;

        int idx = BromaxBattleConfig.attackVariants() ? pick(attrs, mob.getRNG())
                : com.bromax.bromaxbattle.combat.ComboTracker.standard(attrs.attacks);
        AttackDefinition attack = attrs.attacks.get(idx);
        Timing t = timing(held, attack);
        PENDING.put(mob, new Pending(target, mob.world.getTotalWorldTime() + t.hit, attack.damageMultiplier));
        OpNetwork.sendToTracking(mob, new OpNetwork.MobSwing(mob.getEntityId(), idx, t.ticks, t.hit));
        return true;
    }

    /** In mobs.weaponMoves, or humanoid-shaped with features.anyHumanoidMobs on; never in mobs.noWeaponMoves. */
    public static boolean takesPart(EntityLiving mob) {
        ResourceLocation id = EntityList.getKey(mob);
        if (id != null && EXCLUDED.contains(id)) return false;
        if (id != null && MOVERS.contains(id)) return true;
        return BromaxBattleConfig.mobAttacksAnyHumanoid() && humanoidShaped(mob);
    }

    /**
     * The server can't see models, so "humanoid" goes by size: person-sized and upright
     * (1.4 to 2.4 blocks tall, at most a block wide, about twice as tall as wide).
     */
    public static boolean humanoidShaped(EntityLiving mob) {
        float w = mob.width, h = mob.height;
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
        if (attrs == null || attrs.attacks.isEmpty()) attrs = WeaponRegistry.INSTANCE.getCategoryDefaults(WeaponCategory.GAUNTLETS);
        return attrs == null || attrs.attacks.isEmpty() ? null : attrs;
    }

    public static final class Timing {
        public final int ticks, hit;
        Timing(int ticks, int hit) { this.ticks = ticks; this.hit = hit; }
    }

    /**
     * How long the swing lasts and when it strikes. A player's cooldown with this weapon, over the
     * variant's speed; stretched when the strike would come sooner than minWindupTicks.
     */
    public static Timing timing(ItemStack held, AttackDefinition attack) {
        double speed = 4.0;
        for (AttributeModifier m : held.getAttributeModifiers(EntityEquipmentSlot.MAINHAND).get(SharedMonsterAttributes.ATTACK_SPEED.getName())) {
            if (m.getOperation() == 0) speed += m.getAmount();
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

    private static int pick(WeaponAttributes attrs, Random random) {
        if (attrs.totalWeight <= 0) return 0;
        int roll = random.nextInt(attrs.totalWeight);
        for (int i = 0; i < attrs.attacks.size(); i++) {
            roll -= attrs.attacks.get(i).weight;
            if (roll < 0) return i;
        }
        return 0;
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PENDING.isEmpty()) return;
        List<Map.Entry<EntityLiving, Pending>> due = new ArrayList<>();
        for (Iterator<Map.Entry<EntityLiving, Pending>> it = PENDING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<EntityLiving, Pending> e = it.next();
            EntityLiving mob = e.getKey();
            if (mob == null || mob.isDead || !mob.isEntityAlive()) { it.remove(); continue; }
            if (mob.world.getTotalWorldTime() >= e.getValue().hitAt) { due.add(e); it.remove(); }
        }
        for (Map.Entry<EntityLiving, Pending> e : due) release(e.getKey(), e.getValue());
    }

    /** 1.12.2's melee reach (EntityAIAttackMelee): (2 x mob width)^2 + target width, against the squared distance. */
    private static boolean inReach(EntityLiving mob, EntityLivingBase target) {
        double reach = mob.width * 2.0 * mob.width * 2.0 + target.width;
        return mob.getDistanceSq(target.posX, target.getEntityBoundingBox().minY, target.posZ) <= reach;
    }

    private static void release(EntityLiving mob, Pending p) {
        EntityLivingBase target = p.target;
        if (!target.isEntityAlive() || target.isDead || target.world != mob.world) return;
        if (!inReach(mob, target)) return; // stepped out of reach: a miss
        RELEASING.set(mob);
        releasingDamage = p.damage;
        try {
            mob.attackEntityAsMob(target);
        } finally {
            RELEASING.remove();
            releasingDamage = 1f;
        }
    }

    @SubscribeEvent
    public void onHurt(LivingHurtEvent event) {
        EntityLiving mob = RELEASING.get();
        if (mob != null && event.getSource().getTrueSource() == mob && releasingDamage != 1f) {
            event.setAmount(event.getAmount() * releasingDamage);
        }
    }

    /** Test hook: whether the mob is mid-swing. */
    public static boolean isSwinging(EntityLiving mob) {
        return PENDING.containsKey(mob);
    }

    static Set<ResourceLocation> movers() { return MOVERS; }
    static List<String> defaults() { return Arrays.asList(DEFAULT_MOVERS); }
}
