package com.bromax.bromaxbattle.overpower.bench;

import com.bromax.bromaxbattle.BromaxBattle;
import com.bromax.bromaxbattle.overpower.registry.OpRegistries;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.ITileEntityProvider;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Weaponsmith's Bench: holds one weapon on display. Right-click with a weapon to place it,
 * right-click empty-handed to examine it (Overpower profile, variants, traits), sneak-right-click
 * empty-handed to take it back.
 */
public class BenchBlock extends Block implements ITileEntityProvider {
    private static final AxisAlignedBB SHAPE = new AxisAlignedBB(0, 0, 0, 1, 14 / 16.0, 1);

    public BenchBlock() {
        super(Material.WOOD);
        setHardness(2.5f);
        setSoundType(SoundType.WOOD);
        setRegistryName(BromaxBattle.MOD_ID, "weaponsmith_bench");
        setUnlocalizedName(BromaxBattle.MOD_ID + ".weaponsmith_bench");
        setCreativeTab(OpRegistries.TAB);
        setDefaultState(blockState.getBaseState().withProperty(BlockHorizontal.FACING, EnumFacing.NORTH));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, BlockHorizontal.FACING);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(BlockHorizontal.FACING, EnumFacing.getHorizontal(meta));
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(BlockHorizontal.FACING).getHorizontalIndex();
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing, float hitX, float hitY,
                                            float hitZ, int meta, EntityLivingBase placer) {
        return getDefaultState().withProperty(BlockHorizontal.FACING, placer.getHorizontalFacing().getOpposite());
    }

    @Override
    @SuppressWarnings("deprecation")
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return SHAPE;
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean isFullCube(IBlockState state) {
        return false;
    }

    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return new BenchTile();
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand,
                                    EnumFacing facing, float hitX, float hitY, float hitZ) {
        TileEntity te = world.getTileEntity(pos);
        if (!(te instanceof BenchTile)) return false;
        BenchTile bench = (BenchTile) te;
        ItemStack held = player.getHeldItem(hand);
        if (bench.getItem().isEmpty()) {
            if (WeaponRegistry.INSTANCE.getAttributes(held) == null) return false;
            if (!world.isRemote) bench.setItem(held.splitStack(1));
            return true;
        }
        if (hand != EnumHand.MAIN_HAND || !player.getHeldItemMainhand().isEmpty()) return false;
        if (player.isSneaking()) {
            if (!world.isRemote) {
                ItemStack out = bench.getItem().copy();
                bench.setItem(ItemStack.EMPTY);
                if (!player.addItemStackToInventory(out)) player.dropItem(out, false);
            }
            return true;
        }
        if (world.isRemote) BromaxBattle.proxy.openBench(bench.getItem());
        return true;
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof BenchTile && !((BenchTile) te).getItem().isEmpty()) {
            InventoryHelper.spawnItemStack(world, pos.getX(), pos.getY(), pos.getZ(), ((BenchTile) te).getItem());
        }
        super.breakBlock(world, pos, state);
    }
}
