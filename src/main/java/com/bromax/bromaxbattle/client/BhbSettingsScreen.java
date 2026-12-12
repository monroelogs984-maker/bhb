package com.bromax.bromaxbattle.client;

import com.bromax.bromaxbattle.config.BromaxBattleConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.common.config.Property;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * BHB Settings: one on/off button per feature. Opened from the pause menu or the Mods list.
 * Combat rules come from the server's config, so they are locked while playing on someone else's server.
 */
@SideOnly(Side.CLIENT)
public class BhbSettingsScreen extends GuiScreen {
    private static final int W = 150, H = 20, GAP = 4, ROW = H + 2;
    private static final String K = "screen.bromax_battle.settings.";

    private final GuiScreen parent;
    private final List<Toggle> toggles = new ArrayList<>();
    private GuiButton shake;
    private int rulesBottom;

    public BhbSettingsScreen(GuiScreen parent) {
        this.parent = parent;
    }

    /** On/off button bound to a config switch, with a hover description. */
    private final class Toggle extends GuiButton {
        final Property value;
        final String key;

        Toggle(int id, Property value, String key, int x, int y) {
            super(id, x, y, W, H, "");
            this.value = value;
            this.key = key;
            refresh();
        }

        void refresh() {
            displayString = I18n.format(K + key) + ": " + I18n.format(value.getBoolean() ? "options.on" : "options.off");
        }

        void flip() {
            value.set(!value.getBoolean());
            BromaxBattleConfig.save();
            refresh();
        }
    }

    /** On someone else's server, its config decides the combat rules. */
    private static boolean rulesLocked() {
        Minecraft mc = Minecraft.getMinecraft();
        return mc.world != null && !mc.isSingleplayer();
    }

    @Override
    public void initGui() {
        buttonList.clear();
        toggles.clear();
        int left = width / 2 - W - GAP / 2, right = width / 2 + GAP / 2;
        int y = 46, id = 0;
        boolean locked = rulesLocked();
        Property[] rules = {
            BromaxBattleConfig.ATTACK_VARIANTS, BromaxBattleConfig.SWEEP_ATTACKS,
            BromaxBattleConfig.OFFHAND_ATTACKS, BromaxBattleConfig.GUARD,
            BromaxBattleConfig.OVERPOWER, BromaxBattleConfig.GLARE_STRIKE,
            BromaxBattleConfig.SPECIAL_ATTACKS, BromaxBattleConfig.SPEED_BONUS,
            BromaxBattleConfig.MOB_ATTACKS, BromaxBattleConfig.MOB_ATTACKS_ANY_HUMANOID,
        };
        String[] ruleKeys = {"attack_variants", "sweep_attacks", "offhand_attacks", "guard", "overpower", "glare_strike",
                "special_attacks", "speed_bonus", "mob_attacks", "mob_attacks_any"};
        for (int i = 0; i < rules.length; i++) {
            Toggle t = new Toggle(id++, rules[i], ruleKeys[i], i % 2 == 0 ? left : right, y + (i / 2) * ROW);
            t.enabled = !locked;
            toggles.add(t);
            buttonList.add(t);
        }
        rulesBottom = y + ((rules.length + 1) / 2) * ROW;

        y = rulesBottom + 16;
        Property[] mine = {
            BromaxBattleConfig.HOLD_TO_ATTACK, BromaxBattleConfig.COMBAT_SOUNDS, BromaxBattleConfig.SHOW_MENU_BUTTON,
            BromaxBattleConfig.VANILLA_SOUNDS,
        };
        String[] mineKeys = {"hold_to_attack", "combat_sounds", "menu_button", "vanilla_sounds"};
        for (int i = 0; i < mine.length; i++) {
            Toggle t = new Toggle(id++, mine[i], mineKeys[i], i % 2 == 0 ? left : right, y + (i / 2) * ROW);
            toggles.add(t);
            buttonList.add(t);
        }
        shake = new GuiButton(100, left, y + 2 * ROW, W, H, "");
        refreshShake();
        buttonList.add(shake);
        buttonList.add(new GuiButton(101, right, y + 2 * ROW, W, H, I18n.format("screen.bromax_battle.specials.button")));
        buttonList.add(new GuiButton(102, width / 2 - 100, height - 28, 200, 20, I18n.format("gui.done")));
    }

    private int shakeLevel() {
        return Math.max(0, Math.min(2, Math.round(BromaxBattleConfig.screenShake() * 2)));
    }

    private void refreshShake() {
        shake.displayString = I18n.format(K + "shake") + ": " + I18n.format(K + "shake." + shakeLevel());
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button instanceof Toggle) {
            ((Toggle) button).flip();
        } else if (button.id == 100) {
            BromaxBattleConfig.SCREEN_SHAKE.set(((shakeLevel() + 1) % 3) / 2.0);
            BromaxBattleConfig.save();
            refreshShake();
        } else if (button.id == 101) {
            mc.displayGuiScreen(new com.bromax.bromaxbattle.client.special.SpecialChoiceScreen(this));
        } else if (button.id == 102) {
            mc.displayGuiScreen(parent);
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        super.drawScreen(mouseX, mouseY, partialTicks);
        drawCenteredString(fontRenderer, I18n.format(K.substring(0, K.length() - 1)), width / 2, 12, 0xFFFFFF);
        drawCenteredString(fontRenderer, TextFormatting.GOLD + I18n.format(rulesLocked() ? K + "rules_server" : K + "rules"),
                width / 2, 34, 0xFFFFFF);
        drawCenteredString(fontRenderer, TextFormatting.GOLD + I18n.format(K + "yours"), width / 2, rulesBottom + 4, 0xFFFFFF);
        for (GuiButton b : buttonList) {
            if (mouseX < b.x || mouseY < b.y || mouseX >= b.x + b.width || mouseY >= b.y + b.height) continue;
            String tip = null;
            if (b instanceof Toggle) {
                Toggle t = (Toggle) b;
                tip = !t.enabled ? I18n.format(K + "locked") : I18n.format(K + t.key + ".desc");
            } else if (b == shake) {
                tip = I18n.format(K + "shake.desc");
            }
            if (tip != null) drawHoveringText(fontRenderer.listFormattedStringToWidth(tip, 220), mouseX, mouseY);
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return true;
    }
}
