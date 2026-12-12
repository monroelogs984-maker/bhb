package com.bromax.bromaxbattle.client;

import com.bromax.bromaxbattle.config.BromaxBattleConfig;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** A "BHB Settings" button in the pause menu's bottom-left corner. */
@SideOnly(Side.CLIENT)
public class PauseMenuButton {
    private static final int ID = 0xB4B, W = 90;

    @SubscribeEvent
    public void onInit(GuiScreenEvent.InitGuiEvent.Post event) {
        if (!(event.getGui() instanceof GuiIngameMenu) || !BromaxBattleConfig.showMenuButton()) return;
        event.getButtonList().add(new GuiButton(ID, 4, event.getGui().height - 24, W, 20,
                I18n.format("screen.bromax_battle.settings.button")));
    }

    @SubscribeEvent
    public void onAction(GuiScreenEvent.ActionPerformedEvent.Pre event) {
        if (event.getGui() instanceof GuiIngameMenu && event.getButton().id == ID) {
            event.getGui().mc.displayGuiScreen(new BhbSettingsScreen(event.getGui()));
            event.setCanceled(true);
        }
    }
}
