package com.bromax.bromaxbattle.overpower.client;

import com.bromax.bromaxbattle.overpower.profile.ProfileRegistry;
import com.bromax.bromaxbattle.overpower.profile.WeaponProfile;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.List;
import java.util.Locale;

/** Shift-expanded Overpower stats on every BHB weapon tooltip. */
@SideOnly(Side.CLIENT)
public class OverpowerTooltip {

    private static final String[] LEVEL_KEYS = {"very_low", "low", "standard", "good", "excellent"};

    @SubscribeEvent
    public void onTooltip(ItemTooltipEvent event) {
        WeaponProfile profile = ProfileRegistry.of(event.getItemStack());
        if (profile == null) return;
        List<String> lines = event.getToolTip();
        if (!GuiScreen.isShiftKeyDown()) {
            lines.add(TextFormatting.DARK_GRAY + I18n.format("tooltip.bromax_battle.hold_shift"));
            return;
        }
        lines.add(TextFormatting.DARK_RED + I18n.format("tooltip.bromax_battle.header"));
        lines.add(statLine("overpower", profile.overpower(), TextFormatting.RED));
        lines.add(statLine("glare", profile.glare(), TextFormatting.GOLD));
        lines.add(TextFormatting.GRAY + I18n.format("tooltip.bromax_battle.damage", tradeoff(profile)));
    }

    /** "+1.5%" in green, "-3.0%" in red, "±0%" in gray, followed by gray again. */
    public static String tradeoff(WeaponProfile profile) {
        float pct = (profile.damageMultiplier(ProfileRegistry.damagePerLevel()) - 1f) * 100f;
        String value = Math.abs(pct) < 0.05f ? "±0%" : String.format(Locale.ROOT, "%+.1f%%", pct);
        TextFormatting color = pct > 0.05f ? TextFormatting.GREEN : pct < -0.05f ? TextFormatting.RED : TextFormatting.GRAY;
        return color + value + TextFormatting.GRAY;
    }

    /** "Overpower: ■■■□□ Good" */
    public static String statLine(String stat, int level, TextFormatting color) {
        int filled = level + 3; // -2..+2 -> 1..5 pips
        StringBuilder pips = new StringBuilder();
        for (int i = 1; i <= 5; i++) pips.append(i <= filled ? '■' : '□');
        return TextFormatting.GRAY + I18n.format("tooltip.bromax_battle." + stat,
                color + pips.toString() + TextFormatting.GRAY,
                color + I18n.format("tooltip.bromax_battle.level." + LEVEL_KEYS[level + 2]) + TextFormatting.GRAY);
    }
}
