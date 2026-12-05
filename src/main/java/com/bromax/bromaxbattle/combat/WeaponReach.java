package com.bromax.bromaxbattle.combat;

import com.bromax.bromaxbattle.BromaxBattle;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.common.ForgeMod;

/** Lets long weapons hit from further away: an entity reach bonus that follows the main hand. */
public class WeaponReach {
    private static final java.util.UUID ID = java.util.UUID.nameUUIDFromBytes(
            (BromaxBattle.MOD_ID + ":weapon_reach").getBytes(java.nio.charset.StandardCharsets.UTF_8));

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        var reach = player.getAttribute(ForgeMod.ENTITY_REACH.get());
        if (reach == null) return;
        WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(player.getMainHandItem());
        float extra = attrs == null ? 0f : AoeCalculator.extraReach(attrs.category);
        var current = reach.getModifier(ID);
        if (current != null && current.getAmount() == extra) return;
        if (current != null) reach.removeModifier(ID);
        if (extra > 0f) reach.addTransientModifier(new AttributeModifier(ID, "BHB weapon reach", extra, AttributeModifier.Operation.ADDITION));
    }
}
