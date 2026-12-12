package com.bromax.bromaxbattle.client;

import com.bromax.bromaxbattle.config.BromaxBattleConfig;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.client.event.ScreenEvent;

/** Adds "BHB Settings" to the pause menu, left of the Options button (bottom-left corner if there's no room). */
public class PauseMenuButton {
    private static final int W = 98;

    @SubscribeEvent
    public void onInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof PauseScreen pause) || event.getListenersList().isEmpty()) return; // F3+Esc: no menu
        if (!BromaxBattleConfig.showMenuButton()) return;
        int x = 4, y = pause.height - 24;
        for (var child : event.getListenersList()) {
            if (child instanceof AbstractWidget w && w.getMessage().getContents() instanceof TranslatableContents t
                    && t.getKey().equals("menu.options") && w.getX() - 4 - W >= 2) {
                x = w.getX() - 4 - W;
                y = w.getY();
                break;
            }
        }
        event.addListener(Button.builder(Component.translatable("screen.bromax_battle.settings.button"),
                b -> pause.getMinecraft().setScreen(new BhbSettingsScreen(pause))).bounds(x, y, W, 20).build());
    }
}
