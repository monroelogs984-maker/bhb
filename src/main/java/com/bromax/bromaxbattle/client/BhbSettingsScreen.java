package com.bromax.bromaxbattle.client;

import com.bromax.bromaxbattle.config.BromaxBattleConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.ForgeConfigSpec;

/**
 * BHB Settings: one on/off button per feature. Opened from the pause menu or the Mods list.
 * Combat rules come from the server's config, so they are locked while playing on someone else's server.
 */
public class BhbSettingsScreen extends Screen {
    private static final int W = 150, H = 20, GAP = 4, ROW = H + 2;

    private final Screen parent;

    public BhbSettingsScreen(Screen parent) {
        super(Component.translatable("screen.bromax_battle.settings"));
        this.parent = parent;
    }

    /** On someone else's server, its config decides the combat rules. */
    private static boolean rulesLocked() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.getSingleplayerServer() == null;
    }

    @Override
    protected void init() {
        int left = width / 2 - W - GAP / 2, right = width / 2 + GAP / 2;
        int y = 46;
        boolean locked = rulesLocked();
        ForgeConfigSpec.BooleanValue[] rules = {
            BromaxBattleConfig.ATTACK_VARIANTS, BromaxBattleConfig.SWEEP_ATTACKS,
            BromaxBattleConfig.OFFHAND_ATTACKS, BromaxBattleConfig.GUARD,
            BromaxBattleConfig.OVERPOWER, BromaxBattleConfig.GLARE_STRIKE,
            BromaxBattleConfig.SPECIAL_ATTACKS, BromaxBattleConfig.ENABLE_SPEED_DAMAGE_BONUS,
            BromaxBattleConfig.MOB_ATTACKS, BromaxBattleConfig.MOB_ATTACKS_ANY_HUMANOID,
        };
        String[] ruleKeys = {"attack_variants", "sweep_attacks", "offhand_attacks", "guard", "overpower", "glare_strike", "special_attacks", "speed_bonus", "mob_attacks", "mob_attacks_any"};
        for (int i = 0; i < rules.length; i++) {
            CycleButton<Boolean> b = toggle(rules[i], ruleKeys[i], i % 2 == 0 ? left : right, y + (i / 2) * ROW);
            if (locked) {
                b.active = false;
                b.setTooltip(Tooltip.create(Component.translatable("screen.bromax_battle.settings.locked")));
            }
            addRenderableWidget(b);
        }
        rulesBottom = y + ((rules.length + 1) / 2) * ROW;

        y = rulesBottom + 16;
        ForgeConfigSpec.BooleanValue[] mine = {
            BromaxBattleConfig.HOLD_TO_ATTACK, BromaxBattleConfig.COMBAT_SOUNDS, BromaxBattleConfig.SHOW_MENU_BUTTON,
            BromaxBattleConfig.VANILLA_SOUNDS,
        };
        String[] mineKeys = {"hold_to_attack", "combat_sounds", "menu_button", "vanilla_sounds"};
        for (int i = 0; i < mine.length; i++) {
            addRenderableWidget(toggle(mine[i], mineKeys[i], i % 2 == 0 ? left : right, y + (i / 2) * ROW));
        }
        // screen shake: off / half / full
        int shake = (int) Math.round(BromaxBattleConfig.screenShake() * 2);
        addRenderableWidget(CycleButton.<Integer>builder(v -> Component.translatable("screen.bromax_battle.settings.shake." + v))
                .withValues(0, 1, 2).withInitialValue(Math.max(0, Math.min(2, shake)))
                .withTooltip(v -> Tooltip.create(Component.translatable("screen.bromax_battle.settings.shake.desc")))
                .create(left, y + 2 * ROW, W, H, Component.translatable("screen.bromax_battle.settings.shake"), (b, v) -> {
                    BromaxBattleConfig.SCREEN_SHAKE.set(v / 2.0);
                    BromaxBattleConfig.SPEC.save();
                }));
        addRenderableWidget(Button.builder(Component.translatable("screen.bromax_battle.specials.button"),
                b -> minecraft.setScreen(new com.bromax.bromaxbattle.client.special.SpecialChoiceScreen(this)))
                .bounds(right, y + 2 * ROW, W, H).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(width / 2 - 100, height - 28, 200, 20).build());
    }

    private int rulesBottom;

    private CycleButton<Boolean> toggle(ForgeConfigSpec.BooleanValue value, String key, int x, int y) {
        return CycleButton.onOffBuilder(value.get())
                .withTooltip(v -> Tooltip.create(Component.translatable("screen.bromax_battle.settings." + key + ".desc")))
                .create(x, y, W, H, Component.translatable("screen.bromax_battle.settings." + key), (b, v) -> {
                    value.set(v);
                    BromaxBattleConfig.SPEC.save();
                });
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.drawCenteredString(font, title, width / 2, 12, 0xFFFFFF);
        Component rules = Component.translatable(rulesLocked() ? "screen.bromax_battle.settings.rules_server"
                : "screen.bromax_battle.settings.rules").withStyle(ChatFormatting.GOLD);
        g.drawCenteredString(font, rules, width / 2, 34, 0xFFFFFF);
        g.drawCenteredString(font, Component.translatable("screen.bromax_battle.settings.yours").withStyle(ChatFormatting.GOLD),
                width / 2, rulesBottom + 4, 0xFFFFFF);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}
