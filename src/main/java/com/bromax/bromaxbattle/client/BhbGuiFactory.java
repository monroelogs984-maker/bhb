package com.bromax.bromaxbattle.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.fml.client.IModGuiFactory;

import java.util.Collections;
import java.util.Set;

/** The Mods list's Config button opens BHB Settings. */
public class BhbGuiFactory implements IModGuiFactory {
    @Override public void initialize(Minecraft mc) {}
    @Override public boolean hasConfigGui() { return true; }
    @Override public GuiScreen createConfigGui(GuiScreen parent) { return new BhbSettingsScreen(parent); }
    @Override public Set<RuntimeOptionCategoryElement> runtimeGuiCategories() { return Collections.emptySet(); }
}
