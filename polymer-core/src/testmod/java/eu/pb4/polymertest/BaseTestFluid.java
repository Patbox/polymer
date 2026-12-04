package eu.pb4.polymertest;

import eu.pb4.polymer.core.api.utils.PolymerObject;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;

public abstract class BaseTestFluid extends FlowingFluid implements PolymerObject {
    protected BaseTestFluid(Properties properties) {
        super(properties);
    }

    @Override
    protected void beforeDestroyingBlock(LevelAccessor world, BlockPos pos, BlockState state) {
        final BlockEntity blockEntity = state.hasBlockEntity() ? world.getBlockEntity(pos) : null;
        Block.dropResources(state, world, pos, blockEntity);
    }

    @Override
    protected int getDropOff(LevelReader worldView) {
        return 1;
    }

    @Override
    public int getTickDelay(LevelReader worldView) {
        return 5;
    }

    @Override
    protected float getExplosionResistance() {
        return 1.0F;
    }
}
