package com.bromax.bromaxbattle.overpower.client;

import com.bromax.bromaxbattle.overpower.dualwield.DualWield;
import com.bromax.bromaxbattle.overpower.profile.ProfileRegistry;
import com.bromax.bromaxbattle.overpower.profile.WeaponProfile;
import com.bromax.bromaxbattle.weapon.AttackDefinition;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.bromax.bromaxbattle.weapon.WeaponCategory;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The Weaponsmith's Bench examine view: everything BHB and Overpower know about a weapon. */
@SideOnly(Side.CLIENT)
public class BenchScreen extends GuiScreen {
    private final ItemStack stack;
    private final List<String> lines = new ArrayList<>();

    public static void open(ItemStack stack) {
        Minecraft.getMinecraft().displayGuiScreen(new BenchScreen(stack.copy()));
    }

    private BenchScreen(ItemStack stack) {
        this.stack = stack;
    }

    @Override
    public void initGui() {
        lines.clear();
        WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(stack);
        if (attrs == null) return;
        WeaponCategory cat = attrs.category;
        String catName = cat.name().toLowerCase(Locale.ROOT);
        String gray = TextFormatting.GRAY.toString();
        lines.add(gray + I18n.format("screen.bromax_battle.bench.category",
                TextFormatting.WHITE + I18n.format("category.bromax_battle." + catName) + gray));
        String descKey = "screen.bromax_battle.bench.category_desc." + catName;
        if (I18n.hasKey(descKey) && !I18n.format(descKey).isEmpty()) {
            lines.add(TextFormatting.DARK_GRAY + "" + TextFormatting.ITALIC + I18n.format(descKey));
        }
        lines.add(gray + I18n.format(cat.isTwoHanded() ? "screen.bromax_battle.bench.two_handed" : "screen.bromax_battle.bench.one_handed"));
        lines.add(gray + String.format(Locale.ROOT, "Attack damage %.1f   Attack speed %.2f   (%d ticks per full swing)",
                1f + added(stack, SharedMonsterAttributes.ATTACK_DAMAGE.getName()),
                4f + added(stack, SharedMonsterAttributes.ATTACK_SPEED.getName()), DualWield.lockTicks(stack)));
        lines.add("");

        WeaponProfile p = ProfileRegistry.get(cat);
        lines.add(TextFormatting.DARK_RED + I18n.format("tooltip.bromax_battle.header"));
        lines.add(OverpowerTooltip.statLine("overpower", p.overpower(), TextFormatting.RED));
        lines.add(OverpowerTooltip.statLine("glare", p.glare(), TextFormatting.GOLD));
        lines.add(gray + I18n.format("tooltip.bromax_battle.damage", OverpowerTooltip.tradeoff(p)));
        lines.add("");

        lines.add(TextFormatting.YELLOW + I18n.format("screen.bromax_battle.bench.attacks"));
        for (AttackDefinition a : attrs.attacks) {
            String kind = a.speedMultiplier < 0.99f ? "heavy" : a.speedMultiplier > 1.01f ? "light" : "default";
            TextFormatting color = kind.equals("heavy") ? TextFormatting.RED : kind.equals("light") ? TextFormatting.AQUA : TextFormatting.WHITE;
            lines.add(gray + I18n.format("screen.bromax_battle.bench.attack",
                    color + I18n.format("screen.bromax_battle.bench.kind." + kind) + gray,
                    Math.round(100f * a.weight / Math.max(1, attrs.totalWeight)),
                    String.format(Locale.ROOT, "%.2f", a.speedMultiplier),
                    String.format(Locale.ROOT, "%.2f", a.damageMultiplier),
                    a.hitDelay));
        }
        lines.add("");

        // The item's own tooltip carries mod traits (BMM etc.)
        List<String> tip = stack.getTooltip(mc.player, ITooltipFlag.TooltipFlags.NORMAL);
        if (tip.size() > 1) {
            lines.add(TextFormatting.YELLOW + I18n.format("screen.bromax_battle.bench.details"));
            for (int i = 1; i < tip.size() && i < 14; i++) lines.add(tip.get(i));
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        super.drawScreen(mouseX, mouseY, partialTicks);
        int panelW = Math.min(width - 20, 330);
        int lineH = 10;
        int panelH = Math.min(height - 20, 44 + lines.size() * lineH);
        int x = (width - panelW) / 2, y = (height - panelH) / 2;
        drawRect(x, y, x + panelW, y + panelH, 0xE0101014);
        drawRect(x, y, x + panelW, y + 1, 0xFF8A6A3A);
        drawRect(x, y + panelH - 1, x + panelW, y + panelH, 0xFF8A6A3A);
        drawRect(x, y, x + 1, y + panelH, 0xFF8A6A3A);
        drawRect(x + panelW - 1, y, x + panelW, y + panelH, 0xFF8A6A3A);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + 10, y + 8, 0);
        GlStateManager.scale(2f, 2f, 1f);
        RenderHelper.enableGUIStandardItemLighting();
        itemRender.renderItemAndEffectIntoGUI(stack, 0, 0);
        RenderHelper.disableStandardItemLighting();
        GlStateManager.popMatrix();
        fontRenderer.drawStringWithShadow(stack.getDisplayName(), x + 48, y + 12, 0xFFFFFF);
        fontRenderer.drawString(I18n.format("screen.bromax_battle.bench"), x + 48, y + 24, 0x8A6A3A);
        int ly = y + 42;
        for (String line : lines) {
            if (ly + lineH > y + panelH) break;
            fontRenderer.drawString(line, x + 10, ly, 0xFFFFFF);
            ly += lineH;
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    private static float added(ItemStack stack, String attribute) {
        float v = 0f;
        for (AttributeModifier mod : stack.getAttributeModifiers(EntityEquipmentSlot.MAINHAND).get(attribute)) {
            if (mod.getOperation() == 0) v += (float) mod.getAmount();
        }
        return v;
    }
}
