package com.bromax.bromaxbattle.client.special;

import com.bromax.bromaxbattle.config.BromaxBattleConfig;
import com.bromax.bromaxbattle.special.SpecialAttack;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.bromax.bromaxbattle.weapon.WeaponCategory;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Choose Special Attacks: per weapon type, which of its two specials the Special Attack key uses. */
@SideOnly(Side.CLIENT)
public class SpecialChoiceScreen extends GuiScreen {
    private static final int W = 150, H = 20, GAP = 4;
    private static final int PREV = 1000, NEXT = 1001, DONE = 1002;
    private final GuiScreen parent;
    private final List<WeaponCategory> shown = new ArrayList<>();
    private int page, pages = 1;

    public SpecialChoiceScreen(GuiScreen parent) {
        this.parent = parent;
    }

    private static List<WeaponCategory> types() {
        List<WeaponCategory> out = new ArrayList<>();
        for (WeaponCategory c : WeaponCategory.values()) {
            WeaponAttributes a = WeaponRegistry.INSTANCE.getCategoryDefaults(c);
            if (a != null && !c.isRanged() && (a.specials[0] != null || a.specials[1] != null)) out.add(c);
        }
        return out;
    }

    private static String name(SpecialAttack s) {
        return s == null ? "-" : I18n.format(s.nameKey());
    }

    private static SpecialAttack special(WeaponAttributes a, int slot) {
        return a.specials[slot] == null ? null : SpecialAttack.get(a.specials[slot]);
    }

    private static String label(WeaponCategory c) {
        WeaponAttributes a = WeaponRegistry.INSTANCE.getCategoryDefaults(c);
        SpecialAttack sa = special(a, 0), sb = special(a, 1);
        int slot = sb == null ? 0 : sa == null ? 1 : BromaxBattleConfig.specialSlot(c);
        return I18n.format("category.bromax_battle." + c.name().toLowerCase(Locale.ROOT)) + ": " + name(slot == 1 ? sb : sa);
    }

    @Override
    public void initGui() {
        buttonList.clear();
        shown.clear();
        List<WeaponCategory> types = types();
        int rows = Math.max(1, (height - 90) / (H + GAP));
        int perPage = rows * 2;
        pages = Math.max(1, (types.size() + perPage - 1) / perPage);
        page = Math.min(page, pages - 1);
        int left = width / 2 - W - GAP / 2, right = width / 2 + GAP / 2;
        for (int i = 0; i < perPage && page * perPage + i < types.size(); i++) {
            WeaponCategory c = types.get(page * perPage + i);
            WeaponAttributes a = WeaponRegistry.INSTANCE.getCategoryDefaults(c);
            GuiButton b = new GuiButton(i, i % 2 == 0 ? left : right, 40 + (i / 2) * (H + GAP), W, H, label(c));
            b.enabled = special(a, 0) != null && special(a, 1) != null;
            shown.add(c);
            buttonList.add(b);
        }
        if (pages > 1) {
            buttonList.add(new GuiButton(PREV, width / 2 - 100 - 24, height - 28, 20, 20, "<"));
            buttonList.add(new GuiButton(NEXT, width / 2 + 104, height - 28, 20, 20, ">"));
        }
        buttonList.add(new GuiButton(DONE, width / 2 - 100, height - 28, 200, 20, I18n.format("gui.done")));
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == DONE) { mc.displayGuiScreen(parent); return; }
        if (button.id == PREV) { page = (page + pages - 1) % pages; initGui(); return; }
        if (button.id == NEXT) { page = (page + 1) % pages; initGui(); return; }
        if (button.id >= 0 && button.id < shown.size()) {
            WeaponCategory c = shown.get(button.id);
            BromaxBattleConfig.setSpecialSlot(c, 1 - BromaxBattleConfig.specialSlot(c));
            button.displayString = label(c);
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        super.drawScreen(mouseX, mouseY, partialTicks);
        drawCenteredString(fontRenderer, I18n.format("screen.bromax_battle.specials"), width / 2, 12, 0xFFFFFF);
        drawCenteredString(fontRenderer, I18n.format("screen.bromax_battle.specials.hint"), width / 2, 26, 0xA0A0A0);
        for (GuiButton b : buttonList) {
            if (!b.enabled && b.id < shown.size() && mouseX >= b.x && mouseY >= b.y && mouseX < b.x + b.width && mouseY < b.y + b.height) {
                drawHoveringText(I18n.format("screen.bromax_battle.specials.one"), mouseX, mouseY);
            }
        }
    }
}
