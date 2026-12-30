package dev.exoverse.forge;

import dev.exoverse.core.habitat.RoomScanner;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Adapts a Minecraft level to the core leak detector. */
record LevelGrid(Level level) implements RoomScanner.Grid {
    @Override
    public boolean seals(int x, int y, int z, RoomScanner.Face face) {
        BlockPos pos = new BlockPos(x, y, z);
        BlockState state = level.getBlockState(pos);
        // Simplification: a closed door or trapdoor seals its whole block space.
        if (state.getBlock() instanceof DoorBlock || state.getBlock() instanceof TrapDoorBlock) {
            return !state.getValue(BlockStateProperties.OPEN);
        }
        return state.isFaceSturdy(level, pos, Direction.valueOf(face.name()));
    }

    @Override
    public boolean exists(int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        return !level.isOutsideBuildHeight(pos) && level.hasChunkAt(pos);
    }
}
