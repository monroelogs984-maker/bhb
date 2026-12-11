package com.bromax.bromaxbattle.overpower.combat;

import com.bromax.bromaxbattle.api.BhbApi;
import com.bromax.bromaxbattle.api.BhbHitContext;
import com.bromax.bromaxbattle.overpower.profile.ProfileRegistry;
import com.bromax.bromaxbattle.overpower.profile.WeaponProfile;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Applies each weapon's Overpower trade-off to its melee damage: weapons invested in the
 * Overpower minigame hit slightly softer, low-investment weapons slightly harder (a few percent
 * at most). Runs after BHB's own multipliers.
 */
public class DamageTradeoff {

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onIncomingDamage(LivingHurtEvent event) {
        if (!(event.getSource().getImmediateSource() instanceof EntityPlayer)) return;
        EntityPlayer player = (EntityPlayer) event.getSource().getImmediateSource();
        if (player.world.isRemote) return;
        // Off-hand hits run with the hands swapped, so the hit context names the real weapon
        BhbHitContext hit = BhbApi.currentHit();
        WeaponProfile profile = ProfileRegistry.of(hit != null ? hit.weapon : player.getHeldItemMainhand());
        if (profile == null) return;
        float mult = profile.damageMultiplier(ProfileRegistry.damagePerLevel());
        if (mult != 1f) event.setAmount(event.getAmount() * mult);
    }
}
