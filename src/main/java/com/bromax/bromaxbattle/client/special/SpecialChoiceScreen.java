package com.bromax.bromaxbattle.client.special;

import com.bromax.bromaxbattle.config.BromaxBattleConfig;
import com.bromax.bromaxbattle.special.SpecialAttack;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.bromax.bromaxbattle.weapon.WeaponCategory;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Which special (A or B) each weapon type uses. Types with only one special yet show it locked. */
public class SpecialChoiceScreen extends Screen {
    private static final int W = 150, H = 20, GAP = 4;
    private final Screen parent;
    private int page;

    public SpecialChoiceScreen(Screen parent) {
        super(Component.translatable("screen.bromax_battle.specials"));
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

    @Override
    protected void init() {
        List<WeaponCategory> types = types();
        int rows = Math.max(1, (height - 90) / (H + GAP));
        int perPage = rows * 2, pages = Math.max(1, (types.size() + perPage - 1) / perPage);
        page = Math.min(page, pages - 1);
        int left = width / 2 - W - GAP / 2, right = width / 2 + GAP / 2;
        for (int i = 0; i < perPage && page * perPage + i < types.size(); i++) {
            WeaponCategory c = types.get(page * perPage + i);
            WeaponAttributes a = WeaponRegistry.INSTANCE.getCategoryDefaults(c);
            SpecialAttack sa = a.specials[0] == null ? null : SpecialAttack.get(a.specials[0]);
            SpecialAttack sb = a.specials[1] == null ? null : SpecialAttack.get(a.specials[1]);
            Component typeName = Component.translatable("category.bromax_battle." + c.name().toLowerCase(Locale.ROOT));
            int slot = sb == null ? 0 : sa == null ? 1 : BromaxBattleConfig.specialSlot(c);
            CycleButton<Integer> b = CycleButton.<Integer>builder(v -> name(v == 1 ? sb : sa))
                    .withValues(0, 1).withInitialValue(slot)
                    .create(i % 2 == 0 ? left : right, 40 + (i / 2) * (H + GAP), W, H, typeName,
                            (btn, v) -> BromaxBattleConfig.setSpecialSlot(c, v));
            if (sb == null || sa == null) {
                b.active = false;
                b.setTooltip(Tooltip.create(Component.translatable("screen.bromax_battle.specials.one")));
            }
            addRenderableWidget(b);
        }
        if (pages > 1) {
            addRenderableWidget(Button.builder(Component.literal("<"), b -> { page = (page + pages - 1) % pages; rebuildWidgets(); })
                    .bounds(width / 2 - 100 - 24, height - 28, 20, 20).build());
            addRenderableWidget(Button.builder(Component.literal(">"), b -> { page = (page + 1) % pages; rebuildWidgets(); })
                    .bounds(width / 2 + 104, height - 28, 20, 20).build());
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(width / 2 - 100, height - 28, 200, 20).build());
    }

    private static Component name(SpecialAttack s) {
        return s == null ? Component.literal("-") : Component.translatable(s.nameKey());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.drawCenteredString(font, title, width / 2, 12, 0xFFFFFF);
        g.drawCenteredString(font, Component.translatable("screen.bromax_battle.specials.hint"), width / 2, 26, 0xA0A0A0);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}
