package ru.nick.ntmphysicsplus.block;

import net.minecraft.block.Block;
import net.minecraft.block.ITileEntityProvider;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import ru.nick.ntmphysicsplus.main.PhysicsPlusMain;
import ru.nick.ntmphysicsplus.tile.TileHeatSource;

/**
 * Configurable heat emitter (−200…+1000 °C). The thermal engine pins its cells
 * to the set temperature every step, so it works as a thermostat source/sink.
 */
public class BlockHeatSource extends Block implements ITileEntityProvider {

    public BlockHeatSource() {
        super(Material.IRON);
        setHardness(2.0F);
        setResistance(6.0F);
    }

    @Override
    public TileEntity createNewTileEntity(World worldIn, int meta) {
        return new TileHeatSource();
    }

    @Override
    public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
                                    EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
        if (!worldIn.isRemote) {
            playerIn.openGui(PhysicsPlusMain.instance, 0, worldIn, pos.getX(), pos.getY(), pos.getZ());
        }
        return true;
    }

    @Override
    public void breakBlock(World worldIn, BlockPos pos, IBlockState state) {
        worldIn.removeTileEntity(pos);
        super.breakBlock(worldIn, pos, state);
    }
}
