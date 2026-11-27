package anightdazingzoroark.squirreltweaks.server.blocks;

import anightdazingzoroark.squirreltweaks.server.entities.CushionSeatEntity;
import net.minecraft.block.BlockColored;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.jetbrains.annotations.NotNull;

public class CushionSeatBlock extends BlockColored {
    protected static final AxisAlignedBB AABB = new AxisAlignedBB(0D, 0D, 0D, 1D, 0.5D, 1D);

    public CushionSeatBlock() {
        super(Material.CLOTH);
        this.setSoundType(SoundType.CLOTH);
        this.setHardness(0.8f);
        this.setLightOpacity(0);
    }

    @Override
    @NotNull
    public AxisAlignedBB getBoundingBox(@NotNull IBlockState state, @NotNull IBlockAccess source, @NotNull BlockPos pos) {
        return AABB;
    }

    @Override
    public boolean isOpaqueCube(@NotNull IBlockState state) {
        return false;
    }

    @Override
    public boolean isFullCube(@NotNull IBlockState state) {
        return false;
    }

    @Override
    public @NotNull BlockFaceShape getBlockFaceShape(@NotNull IBlockAccess world, @NotNull IBlockState state, @NotNull BlockPos pos, @NotNull EnumFacing face) {
        return face == EnumFacing.DOWN ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED;
    }

    @Override
    public boolean onBlockActivated(
        @NotNull World world, @NotNull BlockPos pos, @NotNull IBlockState state, @NotNull EntityPlayer player,
        @NotNull EnumHand hand, @NotNull EnumFacing facing, float hitX, float hitY, float hitZ
    ) {
        if (player.isSneaking() || player.isRiding()) return false;
        if (world.isRemote) return true;

        for (CushionSeatEntity seat : world.getEntitiesWithinAABB(CushionSeatEntity.class, new AxisAlignedBB(pos))) {
            if (seat.isBeingRidden()) return true;
            seat.setDead();
        }
        if (!world.getCollisionBoxes(player, player.getEntityBoundingBox().offset(
            pos.getX() + 0.5D - player.posX, pos.getY() + 0.5D - player.posY, pos.getZ() + 0.5D - player.posZ
        )).isEmpty()) return false;

        CushionSeatEntity seat = new CushionSeatEntity(world);
        seat.setPosition(pos.getX() + 0.5D, pos.getY() + 0.25D, pos.getZ() + 0.5D);
        if (world.spawnEntity(seat) && !player.startRiding(seat)) {
            seat.setDead();
        }
        return true;
    }
}
