package com.bromax.bromaxbattle.combat;

import com.bromax.bromaxbattle.BromaxBattle;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Lets long weapons hit from further away: an entity reach bonus that follows the main hand. */
public class WeaponReach {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(BromaxBattle.MOD_ID, "weapon_reach");

    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var reach = player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
        if (reach == null) return;
        WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(player.getMainHandItem());
        float extra = attrs == null ? 0f : AoeCalculator.extraReach(attrs.category);
        var current = reach.getModifier(ID);
        if (extra <= 0f) {
            if (current != null) reach.removeModifier(ID);
        } else if (current == null || current.amount() != extra) {
            reach.addOrUpdateTransientModifier(new AttributeModifier(ID, extra, AttributeModifier.Operation.ADD_VALUE));
        }
    }
}
