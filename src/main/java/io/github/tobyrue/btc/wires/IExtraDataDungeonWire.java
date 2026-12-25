package io.github.tobyrue.btc.wires;

import io.github.sianabeeblebrox.rhdl.BitString;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

import java.util.Arrays;
import java.util.stream.Stream;

public interface IExtraDataDungeonWire {

    /**
     * On {@link IExtraDataDungeonWire} being implemented to a class this method should check what directions in reference to the <code>face</code> to see if it should output extra data, should return a {@link BitString} greater than <code>0b0</code> if that side in that case will output extra data.
     * The parameters represent the offset values rather than the block's own, calculated in the inverse direction of the block's current <code>face</code> orientation (not in the implementation but in the use case).
     * @param state The {@link BlockState} of the block that is being checked to see if it is emitting extra data.
     * @param pos The {@link BlockPos} of the block that is being checked to see if it is emitting extra data.
     * @param face The block face at <code>pos</code> to check for extra data emission.
     * @return The value as a {@link BitString} of the extra data being sent through the <code>face</code> of the block.
     */
    BitString getExtraDataPower(BlockState state, World world, BlockPos pos, Direction face);

    /**
     * The parameters represent the block's own values.
     * @param state The {@link BlockState} of the block being checked to see if it is receiving extra data.
     * @param pos The {@link BlockPos} of the block being checked to see if it is receiving extra data.
     * @param face The faces of the block at <code>pos</code> to check for extra data.
     * @return The {@link BitString} value of the data being sent coming through the <code>face</code> of the block.
     */
    static BitString getReceivingExtraDataPower(BlockState state, World world, BlockPos pos, Direction face) {
        return world.getBlockState(pos.offset(face)).getBlock() instanceof IExtraDataDungeonWire wire
                ? wire.getExtraDataPower(
                world.getBlockState(pos.offset(face)),
                world,
                pos.offset(face),
                face.getOpposite()
        ) : BitString.zero();
    }
}
