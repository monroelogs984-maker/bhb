package com.bromax.bromaxbattle.overpower.client;

import com.bromax.bromaxbattle.overpower.bench.BenchTile;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Lays the displayed weapon flat on the bench top, along the bench's length. */
@SideOnly(Side.CLIENT)
public class BenchRenderer extends TileEntitySpecialRenderer<BenchTile> {
    @Override
    public void render(BenchTile te, double x, double y, double z, float partialTicks, int destroyStage, float alpha) {
        ItemStack stack = te.getItem();
        if (stack.isEmpty() || !te.hasWorld()) return;
        IBlockState state = te.getWorld().getBlockState(te.getPos());
        if (!state.getPropertyKeys().contains(BlockHorizontal.FACING)) return;
        float yaw = state.getValue(BlockHorizontal.FACING).getHorizontalAngle();
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + 0.5, y + 14.2 / 16.0, z + 0.5);
        GlStateManager.rotate(-yaw, 0, 1, 0);
        GlStateManager.rotate(90, 1, 0, 0);
        GlStateManager.rotate(45, 0, 0, 1);
        GlStateManager.scale(0.75f, 0.75f, 0.75f);
        RenderHelper.enableStandardItemLighting();
        Minecraft.getMinecraft().getRenderItem().renderItem(stack, ItemCameraTransforms.TransformType.FIXED);
        RenderHelper.disableStandardItemLighting();
        GlStateManager.popMatrix();
    }
}
