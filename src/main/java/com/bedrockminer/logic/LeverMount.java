package com.bedrockminer.logic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.shapes.CollisionContext;

/** The lever must remain attached while the working piston extends. */
record LeverMount(BlockPos support, Direction face, Direction buildSide) {
    BlockPos pos() {
        return support.relative(face);
    }

    boolean temporary() {
        return buildSide != null;
    }

    static LeverMount find(MiningActions actions, BlockPos base) {
        LeverMount wall = null;
        LeverMount temporary = null;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos pos = base.relative(side);
            if (!actions.inReach(pos) || !actions.level.getBlockState(pos).isAir()) continue;
            for (Direction face : Direction.values()) {
                BlockPos support = pos.relative(face.getOpposite());
                if (support.equals(base) || !actions.inReach(support)) continue;
                var state = actions.level.getBlockState(support);
                if (!state.isFaceSturdy(actions.level, support, face)
                        || state.getMenuProvider(actions.level, support) != null) continue;
                if (face == Direction.UP) return new LeverMount(support, face, null);
                wall = new LeverMount(support, face, null);
            }
            // Only build into empty space. In particular, never place into the portal itself.
            BlockPos floor = pos.below();
            if (temporary == null && actions.inReach(floor) && actions.level.getBlockState(floor).isAir()
                    && !actions.level.hasNeighborSignal(floor)
                    && actions.level.isUnobstructed(Blocks.PISTON.defaultBlockState(), floor, CollisionContext.empty())) {
                temporary = new LeverMount(floor, Direction.UP, side);
            }
        }
        return wall != null ? wall : temporary;
    }
}
