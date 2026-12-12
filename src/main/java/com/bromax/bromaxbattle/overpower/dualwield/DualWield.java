package com.bromax.bromaxbattle.overpower.dualwield;

import com.bromax.bromaxbattle.BromaxBattle;
import com.bromax.bromaxbattle.api.BhbApi;
import com.bromax.bromaxbattle.api.BhbHitContext;
import com.bromax.bromaxbattle.api.BhbHitEvent;
import com.bromax.bromaxbattle.combat.AoeCalculator;
import com.bromax.bromaxbattle.combat.CombatSounds;
import com.bromax.bromaxbattle.combat.GuardHandler;
import com.bromax.bromaxbattle.overpower.combat.OverpowerManager;
import com.bromax.bromaxbattle.overpower.config.OpConfig;
import com.bromax.bromaxbattle.overpower.network.OpNetwork;
import com.bromax.bromaxbattle.weapon.AttackDefinition;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemShield;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraftforge.common.MinecraftForge;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Off-hand attacks: with a BHB weapon in the off hand, right-click attacks with it on its own
 * cooldown (main-hand attacks keep theirs). The off-hand hit uses the off-hand weapon's own damage,
 * enchantments, durability and Overpower profile.
 */
public final class DualWield {
    private DualWield() {}

    private static final Map<UUID, Long> READY_AT = new ConcurrentHashMap<>();
    private static final Map<UUID, Pending> PENDING = new ConcurrentHashMap<>();

    private static final class Pending {
        final int targetId, variant; final Item weapon; final long at;
        Pending(int targetId, int variant, Item weapon, long at) {
            this.targetId = targetId; this.variant = variant; this.weapon = weapon; this.at = at;
        }
    }

    /**
     * Whether this player can attack with the off hand at all (client and server): any BHB weapon
     * in the off hand, alongside anything in the main hand.
     */
    public static boolean canDualWield(EntityPlayer player) {
        if (!com.bromax.bromaxbattle.config.BromaxBattleConfig.offhandAttacks()) return false;
        ItemStack off = player.getHeldItemOffhand();
        if (off.isEmpty() || off.getItem() instanceof ItemShield) return false;
        return WeaponRegistry.INSTANCE.getAttributes(off) != null;
    }

    /** The off-hand wait for a particular swing: its speed stretches or shortens the weapon's own. */
    public static int lockTicks(ItemStack off, AttackDefinition attack) {
        float speed = attack == null ? 1f : Math.max(0.1f, attack.speedMultiplier);
        return Math.max(4, Math.round(lockTicks(off) / speed));
    }

    /** Ticks between off-hand attacks: the vanilla full-charge time for the off-hand weapon's speed. */
    public static int lockTicks(ItemStack off) {
        double add = 0, mult = 0;
        for (AttributeModifier mod : off.getAttributeModifiers(EntityEquipmentSlot.MAINHAND)
                .get(SharedMonsterAttributes.ATTACK_SPEED.getName())) {
            if (mod.getOperation() == 0) add += mod.getAmount();
            else mult += mod.getAmount();
        }
        double speed = (4.0 + add) * (1 + mult);
        if (speed <= 0) return 20;
        return (int) Math.max(4, Math.ceil(20.0 / speed - 0.5 - 1e-6));
    }

    /** Whether the player can hit this target with a weapon, with {@code slack} blocks to spare. */
    public static boolean canReach(EntityPlayer player, Entity target, ItemStack weapon, double slack) {
        WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(weapon);
        double reach = 3.0 + (attrs == null ? 0 : AoeCalculator.extraReach(attrs.category)) + slack;
        double dist = player.getPositionEyes(1f).distanceTo(target.getPositionVector().addVector(0, target.height * 0.5, 0))
                - target.width * 0.5;
        return dist <= reach;
    }

    public static void handle(EntityPlayerMP player, int targetId, int variant) {
        if (!canDualWield(player) || player.isSpectator()) return;
        long now = player.world.getTotalWorldTime();
        Long ready = READY_AT.get(player.getUniqueID());
        if (ready != null && now < ready) return;
        ItemStack off = player.getHeldItemOffhand();
        GuardHandler.lower(player, 0);
        WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(off);
        // The client picked the variant and is already animating it; the hit matches it
        int idx = variant >= 0 && variant < attrs.attacks.size() ? variant : 0;
        AttackDefinition attack = attrs.attacks.isEmpty() ? null : attrs.attacks.get(idx);
        int swing = lockTicks(off, attack);
        READY_AT.put(player.getUniqueID(), now + swing);
        OpNetwork.offhandSwing(player, idx);
        player.swingArm(EnumHand.OFF_HAND);

        Entity e = targetId >= 0 ? player.world.getEntityByID(targetId) : null;
        if (!(e instanceof EntityLivingBase) || !e.isEntityAlive() || e == player) return;
        EntityLivingBase target = (EntityLivingBase) e;
        if (!canReach(player, target, off, 1.0)) return;

        // A Glare Strike can be thrown with either hand
        if (OverpowerManager.tryGlare(player, target, now)) return;

        // Damage lands when the mirrored swing, one off-hand cooldown long, reaches its strike
        long delay = attack == null ? 0 : Math.round(attack.impact * swing);
        PENDING.put(player.getUniqueID(), new Pending(targetId, idx, off.getItem(), now + delay));
    }

    /** Lands off-hand hits that have reached their strike. */
    public static void tick(MinecraftServer server) {
        if (PENDING.isEmpty()) return;
        for (Iterator<Map.Entry<UUID, Pending>> it = PENDING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Pending> e = it.next();
            EntityPlayerMP player = server.getPlayerList().getPlayerByUUID(e.getKey());
            if (player == null) { it.remove(); continue; }
            if (player.world.getTotalWorldTime() < e.getValue().at) continue;
            it.remove();
            land(player, e.getValue());
        }
    }

    private static void land(EntityPlayerMP player, Pending hit) {
        ItemStack off = player.getHeldItemOffhand();
        if (!player.isEntityAlive() || off.getItem() != hit.weapon || !canDualWield(player)) return;
        Entity te = player.world.getEntityByID(hit.targetId);
        if (!(te instanceof EntityLivingBase) || !te.isEntityAlive()) return;
        EntityLivingBase target = (EntityLivingBase) te;
        // a little slack: the target may have stepped back during the swing
        if (!canReach(player, target, off, 1.5)) return;
        WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(off);
        AttackDefinition attack = hit.variant < attrs.attacks.size() ? attrs.attacks.get(hit.variant) : null;
        DamageSource src = DamageSource.causePlayerDamage(player);
        float base = offhandBaseDamage(player, off);
        boolean crit = player.getRNG().nextFloat() < 0.15f;
        if (target.getRevengeTarget() == player) target.hurtResistantTime = 0;

        // Swap the hands for the duration of the hit. Enchantment effects, weapon traits and other
        // mods' damage listeners all read the MAIN hand, so without this an off-hand hit would fire
        // the main weapon's Fire Aspect, BMM traits, etc. Both slots are restored before the tick
        // ends, so no equipment change is detected.
        InventoryPlayer inv = player.inventory;
        int sel = inv.currentItem;
        ItemStack mainStack = inv.mainInventory.get(sel);
        inv.mainInventory.set(sel, off);
        inv.offHandInventory.set(0, mainStack);
        boolean landed = false;
        BhbApi.beginHit(new BhbHitContext(player, off, attack, attrs.category, true));
        try {
            float enchant = EnchantmentHelper.getModifierForCreature(off, target.getCreatureAttribute());
            float damage = (base + enchant) * (attack != null ? attack.damageMultiplier : 1f)
                    * (crit ? 1.5f : 1f) * OpConfig.OFFHAND_DAMAGE;
            // With the hands swapped, these read the off-hand weapon's enchantments
            int fire = EnchantmentHelper.getFireAspectModifier(player);
            int knockback = EnchantmentHelper.getKnockbackModifier(player);
            landed = target.attackEntityFrom(src, damage);
            if (landed) {
                double yaw = Math.toRadians(player.rotationYaw);
                target.knockBack(player, 0.25f + knockback * 0.5f, Math.sin(yaw), -Math.cos(yaw));
                if (fire > 0) target.setFire(fire * 4);
                off.hitEntity(target, player);
                EnchantmentHelper.applyThornEnchantments(target, player);
                EnchantmentHelper.applyArthropodEnchantments(player, target);
            }
        } catch (Exception ex) {
            BromaxBattle.LOGGER.warn("[BHB] Off-hand hit failed: {}", ex.getMessage());
        } finally {
            BhbApi.endHit();
            // The off-hand weapon may have broken (hitEntity shrinks the stack in place)
            ItemStack offAfter = inv.mainInventory.get(sel);
            inv.mainInventory.set(sel, mainStack);
            inv.offHandInventory.set(0, offAfter);
        }
        if (!landed) return;
        if (crit) {
            player.onCriticalHit(target);
            player.world.playSound(null, target.posX, target.posY, target.posZ,
                    SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, SoundCategory.PLAYERS, 1f, 1.1f);
        }
        CombatSounds.playImpact(target, attrs.category, attack);
        MinecraftForge.EVENT_BUS.post(new BhbHitEvent(player, target, attack, attrs.category, crit));
    }

    /** Player base 1 + the off-hand weapon's flat damage + Strength (as the main hand would get). */
    private static float offhandBaseDamage(EntityPlayer player, ItemStack off) {
        float base = 1.0f;
        for (AttributeModifier mod : off.getAttributeModifiers(EntityEquipmentSlot.MAINHAND)
                .get(SharedMonsterAttributes.ATTACK_DAMAGE.getName())) {
            if (mod.getOperation() == 0) base += (float) mod.getAmount();
        }
        PotionEffect str = player.getActivePotionEffect(MobEffects.STRENGTH);
        if (str != null) base += 3.0f * (str.getAmplifier() + 1);
        return Math.max(0f, base);
    }

    public static void clear(UUID id) {
        READY_AT.remove(id);
        PENDING.remove(id);
    }
}
